package com.warzation.application.world;

import com.warzation.application.CommandConflictException;
import com.warzation.application.InvalidCommandException;
import com.warzation.application.ResourceNotFoundException;
import com.warzation.application.player.Player;
import com.warzation.application.rules.GameRules;
import com.warzation.domain.chat.ChatMessage;
import com.warzation.domain.chat.ChatMessageRepository;
import com.warzation.domain.chat.ChatReport;
import com.warzation.domain.chat.ChatReportRepository;
import com.warzation.domain.politics.CabinetRole;
import com.warzation.domain.world.Account;
import com.warzation.domain.world.AccountRepository;
import com.warzation.domain.world.WorldCommand;
import com.warzation.domain.world.WorldCommandRepository;
import com.warzation.domain.world.WorldCountry;
import com.warzation.domain.world.WorldCountryRepository;
import com.warzation.domain.world.WorldKey;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Chat do país e anúncio fixo (Docs/01, seção 12). Só cidadãos ativos leem
 * e escrevem; o governo (chefe de Estado, primeiro-ministro e Ministro do
 * Interior) escreve o anúncio e apaga mensagens denunciadas.
 */
@Service
public class ChatService {

    /** Avisa o tempo real que o chat ou o anúncio do país mudou. */
    public record ChatChanged(String worldId, String countryId) {
    }

    public record Message(String id, PoliticsView.Person author, String body, OffsetDateTime postedAt,
            /** Denúncias: só o governo vê o número; para os outros vem nulo. */
            Integer reports, boolean reportedByMe) {
    }

    public record Announcement(String text, PoliticsView.Person author, OffsetDateTime at) {
    }

    public record ChatView(String countryId, Announcement announcement, boolean moderator,
            /** Quando o jogador pode escrever de novo; nulo se já pode. */
            OffsetDateTime nextPostAt, List<Message> messages) {
    }

    public record ChatResult(UUID commandId, WorldCommandResult.Status status, ChatView chat) {
    }

    private final ChatMessageRepository messages;
    private final ChatReportRepository reports;
    private final WorldCountryRepository countries;
    private final WorldPlayerRepository players;
    private final AccountRepository accounts;
    private final WorldCommandRepository commands;
    private final PlayerService playerService;
    private final Offices offices;
    private final GameRules rules;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public ChatService(ChatMessageRepository messages, ChatReportRepository reports,
            WorldCountryRepository countries, WorldPlayerRepository players, AccountRepository accounts,
            WorldCommandRepository commands, PlayerService playerService, Offices offices, GameRules rules,
            Clock clock, ApplicationEventPublisher events) {
        this.messages = messages;
        this.reports = reports;
        this.countries = countries;
        this.players = players;
        this.accounts = accounts;
        this.commands = commands;
        this.playerService = playerService;
        this.offices = offices;
        this.rules = rules;
        this.clock = clock;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public ChatView chat(Player viewer, String worldId, String countryId) {
        playerService.require(worldId);
        WorldCountry country = country(worldId, countryId);
        requireMember(worldId, countryId, viewer.id());
        return view(worldId, country, viewer.id(), OffsetDateTime.now(clock));
    }

    @Transactional
    public ChatResult post(Player player, UUID commandId, String worldId, String countryId, String body) {
        String text = body == null ? "" : body.strip();
        Optional<ChatResult> duplicate = duplicate(player, commandId, WorldCommand.CHAT_POST, worldId, countryId,
                countryId + ":" + text.hashCode());
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        playerService.require(worldId);
        WorldCountry country = country(worldId, countryId);
        requireMember(worldId, countryId, player.id());
        var politics = rules.politics();
        if (text.isEmpty() || text.length() > politics.chatMessageMax()) {
            throw new InvalidCommandException("Comando inválido",
                    Map.of("body", "de 1 a " + politics.chatMessageMax() + " caracteres"));
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        OffsetDateTime next = nextPostAt(worldId, countryId, player.id(), now);
        if (next != null) {
            throw new WorldRuleException(WorldRuleException.Reason.CHAT_COOLDOWN,
                    "Espere " + politics.chatCooldownSeconds() + " segundos entre mensagens");
        }
        messages.save(new ChatMessage(commandId.toString(), worldId, countryId, player.id(), text, now));
        return done(player, commandId, WorldCommand.CHAT_POST, worldId, country, countryId + ":" + text.hashCode(),
                now);
    }

    @Transactional
    public ChatResult report(Player player, UUID commandId, String worldId, String countryId, String messageId) {
        Optional<ChatResult> duplicate = duplicate(player, commandId, WorldCommand.CHAT_REPORT, worldId, countryId,
                messageId);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        playerService.require(worldId);
        WorldCountry country = country(worldId, countryId);
        requireMember(worldId, countryId, player.id());
        ChatMessage message = message(worldId, countryId, messageId);
        if (message.getAuthorAccountId().equals(player.id())) {
            throw new InvalidCommandException("Comando inválido",
                    Map.of("messageId", "não dá para denunciar a própria mensagem"));
        }
        if (reports.existsById(new ChatReport.Key(messageId, player.id()))) {
            throw new WorldRuleException(WorldRuleException.Reason.ALREADY_REPORTED,
                    "Você já denunciou esta mensagem");
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        reports.save(new ChatReport(messageId, player.id(), now));
        return done(player, commandId, WorldCommand.CHAT_REPORT, worldId, country, messageId, now);
    }

    @Transactional
    public ChatResult remove(Player player, UUID commandId, String worldId, String countryId, String messageId) {
        Optional<ChatResult> duplicate = duplicate(player, commandId, WorldCommand.CHAT_REMOVE, worldId, countryId,
                messageId);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        playerService.require(worldId);
        WorldCountry country = country(worldId, countryId);
        requireModerator(worldId, country, player.id(), "Só o governo apaga mensagens do chat");
        ChatMessage message = message(worldId, countryId, messageId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        message.remove(player.id(), now);
        return done(player, commandId, WorldCommand.CHAT_REMOVE, worldId, country, messageId, now);
    }

    /** {@code text} vazio ou nulo tira o anúncio. */
    @Transactional
    public ChatResult announce(Player player, UUID commandId, String worldId, String countryId, String text) {
        String value = text == null ? "" : text.strip();
        Optional<ChatResult> duplicate = duplicate(player, commandId, WorldCommand.ANNOUNCE, worldId, countryId,
                countryId + ":" + value.hashCode());
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        playerService.require(worldId);
        WorldCountry country = country(worldId, countryId);
        requireModerator(worldId, country, player.id(), "Só o governo escreve o anúncio do país");
        int max = rules.politics().announcementMax();
        if (value.length() > max) {
            throw new InvalidCommandException("Comando inválido", Map.of("text", "até " + max + " caracteres"));
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        country.announce(value.isEmpty() ? null : value, player.id(), now);
        return done(player, commandId, WorldCommand.ANNOUNCE, worldId, country, countryId + ":" + value.hashCode(),
                now);
    }

    /** Governo do país: chefe de Estado, primeiro-ministro e Ministro do Interior. */
    public boolean moderates(String worldId, WorldCountry country, String accountId) {
        return accountId.equals(country.getHeadAccountId()) || accountId.equals(country.getPrimeMinisterAccountId())
                || offices.ministry(worldId, country.getId(), accountId)
                        .filter(role -> role == CabinetRole.INTERIOR).isPresent();
    }

    /** Cidadãos ativos do país: quem recebe o aviso do tempo real. */
    public boolean isMember(String worldId, String countryId, String accountId) {
        return players.findById(new WorldPlayerKey(worldId, accountId))
                .filter(p -> p.isActive() && countryId.equals(p.getCitizenshipCountryId()))
                .isPresent();
    }

    private ChatResult done(Player player, UUID commandId, String type, String worldId, WorldCountry country,
            String argument, OffsetDateTime now) {
        commands.save(WorldCommand.action(commandId, player.id(), type, worldId, argument, now));
        events.publishEvent(new ChatChanged(worldId, country.getId()));
        return new ChatResult(commandId, WorldCommandResult.Status.APPLIED,
                view(worldId, country, player.id(), now));
    }

    private Optional<ChatResult> duplicate(Player player, UUID commandId, String type, String worldId,
            String countryId, String argument) {
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isEmpty()) {
            return Optional.empty();
        }
        if (!previous.get().sameAction(player.id(), type, worldId, argument)) {
            throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
        }
        WorldCountry country = country(worldId, countryId);
        return Optional.of(new ChatResult(commandId, WorldCommandResult.Status.DUPLICATE,
                view(worldId, country, player.id(), OffsetDateTime.now(clock))));
    }

    private ChatView view(String worldId, WorldCountry country, String viewerId, OffsetDateTime now) {
        List<ChatMessage> latest = new ArrayList<>(messages.latest(worldId, country.getId(),
                PageRequest.of(0, rules.politics().chatHistory())));
        Collections.reverse(latest);
        Map<String, List<ChatReport>> reportsByMessage = latest.isEmpty() ? Map.of()
                : reports.findByMessageIdIn(latest.stream().map(ChatMessage::getId).toList()).stream()
                        .collect(Collectors.groupingBy(ChatReport::getMessageId));
        Set<String> ids = new HashSet<>();
        latest.forEach(m -> ids.add(m.getAuthorAccountId()));
        if (country.getAnnouncementBy() != null) {
            ids.add(country.getAnnouncementBy());
        }
        Map<String, String> names = accounts.findAllById(ids).stream()
                .collect(Collectors.toMap(Account::getId, Account::getName));
        boolean moderator = moderates(worldId, country, viewerId);
        List<Message> list = latest.stream().map(m -> {
            List<ChatReport> against = reportsByMessage.getOrDefault(m.getId(), List.of());
            return new Message(m.getId(), new PoliticsView.Person(m.getAuthorAccountId(),
                    names.get(m.getAuthorAccountId())), m.getBody(), m.getPostedAt(),
                    moderator ? against.size() : null,
                    against.stream().anyMatch(r -> r.getReporterAccountId().equals(viewerId)));
        }).toList();
        Announcement announcement = country.getAnnouncement() == null ? null
                : new Announcement(country.getAnnouncement(), new PoliticsView.Person(country.getAnnouncementBy(),
                        names.get(country.getAnnouncementBy())), country.getAnnouncementAt());
        return new ChatView(country.getId(), announcement, moderator,
                nextPostAt(worldId, country.getId(), viewerId, now), list);
    }

    private OffsetDateTime nextPostAt(String worldId, String countryId, String accountId, OffsetDateTime now) {
        return messages.findFirstByWorldIdAndCountryIdAndAuthorAccountIdOrderByPostedAtDesc(worldId, countryId,
                        accountId)
                .map(last -> last.getPostedAt().plusSeconds(rules.politics().chatCooldownSeconds()))
                .filter(next -> next.isAfter(now))
                .orElse(null);
    }

    private WorldCountry country(String worldId, String countryId) {
        return countries.findById(new WorldKey(worldId, countryId))
                .orElseThrow(() -> new ResourceNotFoundException("País " + countryId + " não encontrado"));
    }

    private ChatMessage message(String worldId, String countryId, String messageId) {
        return messages.findById(messageId)
                .filter(m -> m.getWorldId().equals(worldId) && m.getCountryId().equals(countryId) && !m.isRemoved())
                .orElseThrow(() -> new ResourceNotFoundException("Mensagem " + messageId + " não encontrada"));
    }

    private void requireMember(String worldId, String countryId, String accountId) {
        if (!isMember(worldId, countryId, accountId)) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_COUNTRY_MEMBER,
                    "Só cidadãos de " + countryId + " usam o chat do país");
        }
    }

    private void requireModerator(String worldId, WorldCountry country, String accountId, String message) {
        if (!moderates(worldId, country, accountId)) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_MODERATOR, message);
        }
    }
}
