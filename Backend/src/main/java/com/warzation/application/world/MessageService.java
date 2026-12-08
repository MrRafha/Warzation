package com.warzation.application.world;

import com.warzation.application.CommandConflictException;
import com.warzation.application.InvalidCommandException;
import com.warzation.application.player.Player;
import com.warzation.application.rules.GameRules;
import com.warzation.domain.chat.PrivateMessage;
import com.warzation.domain.chat.PrivateMessageRepository;
import com.warzation.domain.politics.CabinetRole;
import com.warzation.domain.world.Account;
import com.warzation.domain.world.AccountRepository;
import com.warzation.domain.world.WorldCommand;
import com.warzation.domain.world.WorldCommandRepository;
import com.warzation.domain.world.WorldCountry;
import com.warzation.domain.world.WorldCountryRepository;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Mensagens privadas entre jogadores do mundo e a mensagem de Estado do
 * Ministro do Interior a todos os cidadãos (Docs/01, seções 8.6 e 12).
 */
@Service
public class MessageService {

    /** Chegou mensagem para estas contas: o tempo real avisa cada uma. */
    public record InboxChanged(String worldId, Set<String> accountIds) {
    }

    public record Contact(String accountId, String name, String countryName) {
    }

    public record Message(String id, PoliticsView.Person from, PoliticsView.Person to,
            /** País da mensagem de Estado; nulo na mensagem privada. */
            String stateCountry, String body, OffsetDateTime sentAt, boolean unread) {
    }

    /** Mensagem de Estado: aparece para o Ministro do Interior. */
    public record StateMessage(String countryId, String countryName,
            /** Quando pode mandar a próxima; nulo se já pode. */
            OffsetDateTime nextAt) {
    }

    public record InboxView(int unread, OffsetDateTime nextSendAt, StateMessage stateMessage,
            List<Contact> contacts, List<Message> messages) {
    }

    public record InboxResult(UUID commandId, WorldCommandResult.Status status, InboxView inbox) {
    }

    private final PrivateMessageRepository messages;
    private final WorldPlayerRepository players;
    private final WorldCountryRepository countries;
    private final AccountRepository accounts;
    private final WorldCommandRepository commands;
    private final PlayerService playerService;
    private final Offices offices;
    private final GameRules rules;
    private final Clock clock;
    private final ApplicationEventPublisher events;
    private final com.warzation.domain.world.PlayerBlockRepository blocks;

    public MessageService(PrivateMessageRepository messages, WorldPlayerRepository players,
            WorldCountryRepository countries, AccountRepository accounts, WorldCommandRepository commands,
            PlayerService playerService, Offices offices, GameRules rules, Clock clock,
            ApplicationEventPublisher events, com.warzation.domain.world.PlayerBlockRepository blocks) {
        this.messages = messages;
        this.players = players;
        this.countries = countries;
        this.accounts = accounts;
        this.commands = commands;
        this.playerService = playerService;
        this.offices = offices;
        this.rules = rules;
        this.clock = clock;
        this.events = events;
        this.blocks = blocks;
    }

    @Transactional(readOnly = true)
    public InboxView inbox(Player viewer, String worldId) {
        requireActive(worldId, viewer.id());
        return view(worldId, viewer.id(), OffsetDateTime.now(clock));
    }

    @Transactional
    public InboxResult send(Player player, UUID commandId, String worldId, String toAccountId, String body) {
        String text = body == null ? "" : body.strip();
        String argument = toAccountId + ":" + text.hashCode();
        Optional<InboxResult> duplicate = duplicate(player, commandId, WorldCommand.SEND_MESSAGE, worldId, argument);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        requireActive(worldId, player.id());
        var politics = rules.politics();
        if (toAccountId == null || toAccountId.equals(player.id())
                || players.findById(new WorldPlayerKey(worldId, toAccountId)).filter(WorldPlayer::isActive)
                        .isEmpty()) {
            throw new InvalidCommandException("Comando inválido",
                    Map.of("toAccountId", "escolha outro jogador ativo do mundo"));
        }
        if (text.isEmpty() || text.length() > politics.privateMessageMax()) {
            throw new InvalidCommandException("Comando inválido",
                    Map.of("body", "de 1 a " + politics.privateMessageMax() + " caracteres"));
        }
        // Quem foi bloqueado não manda mensagem a quem bloqueou (Oyuncu Profili).
        if (blocks.existsById(new com.warzation.domain.world.PlayerBlock.Key(worldId, toAccountId, player.id()))) {
            throw new WorldRuleException(WorldRuleException.Reason.BLOCKED,
                    "Este jogador não recebe mensagens suas");
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (nextSendAt(worldId, player.id(), now) != null) {
            throw new WorldRuleException(WorldRuleException.Reason.CHAT_COOLDOWN,
                    "Espere " + politics.chatCooldownSeconds() + " segundos entre mensagens");
        }
        messages.save(new PrivateMessage(commandId.toString(), worldId, player.id(), toAccountId, null, text, now));
        events.publishEvent(new InboxChanged(worldId, Set.of(toAccountId)));
        return done(player, commandId, WorldCommand.SEND_MESSAGE, worldId, argument, now);
    }

    /** Marca como lidas todas as mensagens recebidas. */
    @Transactional
    public InboxResult read(Player player, UUID commandId, String worldId) {
        Optional<InboxResult> duplicate = duplicate(player, commandId, WorldCommand.READ_MESSAGES, worldId, "all");
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        requireActive(worldId, player.id());
        OffsetDateTime now = OffsetDateTime.now(clock);
        messages.findByWorldIdAndRecipientAccountIdAndReadAtIsNull(worldId, player.id()).forEach(m -> m.read(now));
        return done(player, commandId, WorldCommand.READ_MESSAGES, worldId, "all", now);
    }

    /** O Ministro do Interior manda uma mensagem a cada cidadão ativo do país, uma por intervalo. */
    @Transactional
    public InboxResult stateMessage(Player player, UUID commandId, String worldId, String countryId, String body) {
        String text = body == null ? "" : body.strip();
        String argument = countryId + ":" + text.hashCode();
        Optional<InboxResult> duplicate = duplicate(player, commandId, WorldCommand.STATE_MESSAGE, worldId,
                argument);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        requireActive(worldId, player.id());
        if (offices.ministry(worldId, countryId, player.id()).filter(r -> r == CabinetRole.INTERIOR).isEmpty()) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_IN_CABINET,
                    "Só o Ministro do Interior manda a mensagem de Estado");
        }
        var politics = rules.politics();
        if (text.isEmpty() || text.length() > politics.stateMessageMax()) {
            throw new InvalidCommandException("Comando inválido",
                    Map.of("body", "de 1 a " + politics.stateMessageMax() + " caracteres"));
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (nextStateAt(worldId, countryId, now) != null) {
            throw new WorldRuleException(WorldRuleException.Reason.STATE_MESSAGE_SENT,
                    "A mensagem de Estado do país já saiu; a próxima depois de "
                            + politics.stateMessageIntervalHours() + " h");
        }
        Set<String> recipients = players.findActive(worldId).stream()
                .filter(p -> countryId.equals(p.getCitizenshipCountryId()))
                .map(WorldPlayer::getAccountId)
                .collect(Collectors.toSet());
        for (String recipient : recipients) {
            messages.save(new PrivateMessage(UUID.randomUUID().toString(), worldId, player.id(), recipient,
                    countryId, text, now));
        }
        events.publishEvent(new InboxChanged(worldId, recipients));
        return done(player, commandId, WorldCommand.STATE_MESSAGE, worldId, argument, now);
    }

    public long unread(String worldId, String accountId) {
        return messages.countByWorldIdAndRecipientAccountIdAndReadAtIsNull(worldId, accountId);
    }

    private InboxResult done(Player player, UUID commandId, String type, String worldId, String argument,
            OffsetDateTime now) {
        commands.save(WorldCommand.action(commandId, player.id(), type, worldId, argument, now));
        return new InboxResult(commandId, WorldCommandResult.Status.APPLIED, view(worldId, player.id(), now));
    }

    private Optional<InboxResult> duplicate(Player player, UUID commandId, String type, String worldId,
            String argument) {
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isEmpty()) {
            return Optional.empty();
        }
        if (!previous.get().sameAction(player.id(), type, worldId, argument)) {
            throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
        }
        return Optional.of(new InboxResult(commandId, WorldCommandResult.Status.DUPLICATE,
                view(worldId, player.id(), OffsetDateTime.now(clock))));
    }

    private InboxView view(String worldId, String viewerId, OffsetDateTime now) {
        List<PrivateMessage> list = messages.inbox(worldId, viewerId,
                PageRequest.of(0, rules.politics().inboxHistory()));
        Map<String, WorldCountry> countryById = countries.findByWorldId(worldId).stream()
                .collect(Collectors.toMap(WorldCountry::getId, Function.identity()));
        List<WorldPlayer> active = players.findActive(worldId);
        Set<String> ids = new HashSet<>();
        active.forEach(p -> ids.add(p.getAccountId()));
        list.forEach(m -> {
            ids.add(m.getSenderAccountId());
            ids.add(m.getRecipientAccountId());
        });
        Map<String, String> names = accounts.findAllById(ids).stream()
                .collect(Collectors.toMap(Account::getId, Account::getName));
        List<Contact> contacts = active.stream()
                .filter(p -> !p.getAccountId().equals(viewerId))
                .map(p -> new Contact(p.getAccountId(), names.get(p.getAccountId()),
                        Optional.ofNullable(countryById.get(p.getCitizenshipCountryId()))
                                .map(WorldCountry::getName).orElse(null)))
                .sorted(Comparator.comparing(Contact::name, Comparator.nullsLast(String::compareTo)))
                .toList();
        List<Message> shown = list.stream().map(m -> new Message(m.getId(),
                new PoliticsView.Person(m.getSenderAccountId(), names.get(m.getSenderAccountId())),
                new PoliticsView.Person(m.getRecipientAccountId(), names.get(m.getRecipientAccountId())),
                m.getStateCountryId() == null ? null
                        : Optional.ofNullable(countryById.get(m.getStateCountryId())).map(WorldCountry::getName)
                                .orElse(m.getStateCountryId()),
                m.getBody(), m.getSentAt(),
                m.getRecipientAccountId().equals(viewerId) && m.getReadAt() == null)).toList();
        StateMessage state = offices.ministryOf(worldId, viewerId)
                .filter(member -> member.role() == CabinetRole.INTERIOR)
                .map(member -> new StateMessage(member.countryId(),
                        Optional.ofNullable(countryById.get(member.countryId())).map(WorldCountry::getName)
                                .orElse(member.countryId()),
                        nextStateAt(worldId, member.countryId(), now)))
                .orElse(null);
        return new InboxView((int) unread(worldId, viewerId), nextSendAt(worldId, viewerId, now), state, contacts,
                shown);
    }

    private OffsetDateTime nextSendAt(String worldId, String accountId, OffsetDateTime now) {
        return messages.findFirstByWorldIdAndSenderAccountIdAndStateCountryIdIsNullOrderBySentAtDesc(worldId,
                        accountId)
                .map(last -> last.getSentAt().plusSeconds(rules.politics().chatCooldownSeconds()))
                .filter(next -> next.isAfter(now))
                .orElse(null);
    }

    private OffsetDateTime nextStateAt(String worldId, String countryId, OffsetDateTime now) {
        return messages.findFirstByWorldIdAndStateCountryIdOrderBySentAtDesc(worldId, countryId)
                .map(last -> last.getSentAt().plus(rules.gameMinutes(
                        rules.politics().stateMessageIntervalHours() * 60L)))
                .filter(next -> next.isAfter(now))
                .orElse(null);
    }

    private void requireActive(String worldId, String accountId) {
        playerService.require(worldId);
        players.findById(new WorldPlayerKey(worldId, accountId)).filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
    }
}
