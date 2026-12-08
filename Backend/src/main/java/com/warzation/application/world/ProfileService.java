package com.warzation.application.world;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.warzation.application.CommandConflictException;
import com.warzation.application.InvalidCommandException;
import com.warzation.application.ResourceNotFoundException;
import com.warzation.application.player.Player;
import com.warzation.application.rules.GameRules;
import com.warzation.domain.economy.FactoryRepository;
import com.warzation.domain.military.WarParticipant;
import com.warzation.domain.military.WarRepository;
import com.warzation.domain.politics.GovernmentForm;
import com.warzation.domain.press.ArticleRepository;
import com.warzation.domain.military.WarParticipantRepository;
import com.warzation.domain.politics.CabinetMemberRepository;
import com.warzation.domain.politics.ParliamentSeatRepository;
import com.warzation.domain.politics.Party;
import com.warzation.domain.politics.PartyRepository;
import com.warzation.domain.politics.PartyRole;
import com.warzation.domain.politics.ProvinceGovernorRepository;
import com.warzation.domain.skill.Passive;
import com.warzation.domain.skill.Skill;
import com.warzation.domain.world.Account;
import com.warzation.domain.world.AccountRepository;
import com.warzation.domain.world.PlayerBlock;
import com.warzation.domain.world.PlayerBlockRepository;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldCountry;
import com.warzation.domain.world.WorldCountryRepository;
import com.warzation.domain.world.WorldCommand;
import com.warzation.domain.world.WorldCommandRepository;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldEventRepository;
import com.warzation.domain.world.XpGainRepository;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Perfil público de um jogador (Docs/01, seção 13.3, página Oyuncu Profili).
 * Não mostra saldo nem diamantes: esses só o próprio jogador vê, em
 * {@code GET /me}.
 */
@Service
public class ProfileService {

    public record Place(String id, String name) {
    }

    /** Cargo político: chefe de Estado, primeiro-ministro, ministro, governador ou deputado. */
    public record Office(String kind, String role, Place country, Place province) {
    }

    public record PartyInfo(String id, String name, String acronym, boolean leader) {
    }

    public record Academic(Place province) {
    }

    public record War(long wins, long losses, long wars) {
    }

    /** Coroa do rei: monarca de um país em monarquia; {@code days} nulo se a coroação é anterior ao registro. */
    public record King(Place country, Long days) {
    }

    public record Profile(String accountId, String name, boolean self, String playerClass, Place citizenship,
            Place location, long rank, int level, long xp, long xpToNextLevel, long totalXp, List<Office> offices,
            PartyInfo party, Map<String, Integer> skills, Map<String, Integer> passives, Academic academic,
            int factories, long reputation, OffsetDateTime joinedAt, War war, List<Badges.Earned> badges,
            /** Biografia, Telegram (sem @) e a sigla antes do nome, se o jogador ligou a opção. */
            String bio, String telegram, String partyPrefix, boolean showPartyPrefix, King king,
            /** Se quem vê bloqueou este jogador. */
            boolean blockedByMe,
            long articles, long donated, long recentDamage) {
    }

    public record ProfileResult(UUID commandId, WorldCommandResult.Status status, Profile profile) {
    }

    /** Históricos do perfil: {@code total} é a soma do dinheiro doado, só no de doações. */
    public record History(String kind, List<?> lines, Long total) {
    }

    public record XpLine(String source, long amount, OffsetDateTime at) {
    }

    public record PartyLine(String action, Place party, OffsetDateTime at) {
    }

    public record DonationLine(Place province, long money, Map<String, Long> resources, OffsetDateTime at) {
    }

    public record WarLine(String warId, String kind, Place attacker, Place defender, Place target, String side,
            long damage, int hits, String result, OffsetDateTime lastHitAt, OffsetDateTime closedAt) {
    }

    public record ArticleLine(String id, String title, long score, OffsetDateTime createdAt) {
    }

    public record FactoryLine(String id, String type, int level, Place province, OffsetDateTime createdAt) {
    }

    /** Históricos que o perfil abre. */
    public enum HistoryKind { XP, PARTIDOS, DOACOES, GUERRAS, ARTIGOS, FABRICAS }

    /** Nome do Telegram: 5 a 32 letras, números ou _, começando por letra (regra do próprio Telegram). */
    private static final Pattern TELEGRAM = Pattern.compile("^[A-Za-z][A-Za-z0-9_]{4,31}$");

    /** Mensagem automática do botão Telegram quando o jogador não cadastrou o nome (Oyuncu Profili). */
    static final String TELEGRAM_REQUEST = "Olá! Pode me passar seu nome no Telegram? Cadastre em Perfil, "
            + "Configurações, para aparecer no seu perfil.";

    /** Resultado da busca de jogador por nome. */
    public record Found(String accountId, String name, int level, Place citizenship) {
    }

    private static final int SEARCH_LIMIT = 20;

    private final PlayerService playerService;
    private final WorldPlayerRepository players;
    private final AccountRepository accounts;
    private final WorldCountryRepository countries;
    private final CabinetMemberRepository cabinet;
    private final ProvinceGovernorRepository governors;
    private final ParliamentSeatRepository seats;
    private final PartyRepository parties;
    private final FactoryRepository factories;
    private final WarParticipantRepository participants;
    private final Badges badges;
    private final GameRules rules;
    private final Clock clock;
    private final PlayerBlockRepository blocks;
    private final WorldCommandRepository commands;
    private final WorldEventRepository events;
    private final XpGainRepository xpGains;
    private final ArticleRepository articles;
    private final WarRepository wars;
    private final MessageService messages;
    private final ObjectMapper json;

    public ProfileService(PlayerService playerService, WorldPlayerRepository players, AccountRepository accounts,
            WorldCountryRepository countries, CabinetMemberRepository cabinet, ProvinceGovernorRepository governors,
            ParliamentSeatRepository seats, PartyRepository parties, FactoryRepository factories,
            WarParticipantRepository participants, Badges badges, GameRules rules, Clock clock,
            PlayerBlockRepository blocks, WorldCommandRepository commands, WorldEventRepository events,
            XpGainRepository xpGains, ArticleRepository articles, WarRepository wars, MessageService messages,
            ObjectMapper json) {
        this.playerService = playerService;
        this.players = players;
        this.accounts = accounts;
        this.countries = countries;
        this.cabinet = cabinet;
        this.governors = governors;
        this.seats = seats;
        this.parties = parties;
        this.factories = factories;
        this.participants = participants;
        this.badges = badges;
        this.rules = rules;
        this.clock = clock;
        this.blocks = blocks;
        this.commands = commands;
        this.events = events;
        this.xpGains = xpGains;
        this.articles = articles;
        this.wars = wars;
        this.messages = messages;
        this.json = json;
    }

    /** Perfil de um jogador que está ou já esteve no mundo. */
    @Transactional(readOnly = true)
    public Profile profile(String viewerId, String worldId, String accountId) {
        World world = playerService.require(worldId);
        WorldPlayer them = players.findById(new WorldPlayerKey(worldId, accountId))
                .orElseThrow(() -> new ResourceNotFoundException("Jogador não encontrado neste mundo: " + accountId));
        OffsetDateTime now = OffsetDateTime.now(clock);
        String name = accounts.findById(accountId).map(Account::getName).orElse(accountId);
        Map<String, WorldCountry> countryById = countries.findByWorldId(worldId).stream()
                .collect(Collectors.toMap(WorldCountry::getId, Function.identity()));
        Function<String, Place> country = id -> id == null ? null
                : new Place(id, countryById.containsKey(id) ? countryById.get(id).getName() : id);
        Function<String, Place> province = id -> id == null ? null
                : new Place(id, playerService.provinceName(world, id));

        Map<String, Integer> skills = new LinkedHashMap<>();
        for (Skill skill : Skill.values()) {
            skills.put(skill.name(), them.skillAt(skill, now));
        }
        Map<String, Integer> passives = new LinkedHashMap<>();
        for (Passive passive : Passive.values()) {
            passives.put(passive.name(), them.passive(passive));
        }
        PartyInfo party = them.getPartyId() == null ? null
                : parties.findByWorldIdAndId(worldId, them.getPartyId())
                        .map(p -> partyInfo(p, them.getPartyRole()))
                        .orElse(null);
        return new Profile(accountId, name, accountId.equals(viewerId),
                them.getPlayerClass() == null ? null : them.getPlayerClass().name(),
                country.apply(them.getCitizenshipCountryId()), province.apply(them.locationAt(now)),
                rank(worldId, them), them.getLevel(), them.getXp(), rules.progression().xpToNext(them.getLevel()),
                totalXp(them), offices(worldId, accountId, countryById, country, province), party, skills, passives,
                them.getAcademicProvinceId() == null ? null
                        : new Academic(province.apply(them.getAcademicProvinceId())),
                factories.findByWorldIdAndOwnerAccountIdOrderByCreatedAt(worldId, accountId).size(),
                them.getReputation(), them.getJoinedAt(),
                new War(participants.countWins(worldId, accountId), participants.countLosses(worldId, accountId),
                        participants.countWars(worldId, accountId)),
                badges.of(worldId, accountId),
                them.getBio(), them.getTelegram(),
                them.isShowPartyPrefix() && party != null ? party.acronym() : null, them.isShowPartyPrefix(),
                king(countryById, accountId, country, now),
                viewerId != null && blocks.existsById(new PlayerBlock.Key(worldId, viewerId, accountId)),
                articles.countByWorldIdAndAuthorAccountId(worldId, accountId),
                donations(worldId, accountId).stream().mapToLong(DonationLine::money).sum(),
                recentDamage(worldId, accountId, now));
    }

    // ------------------------------------------------------------ comandos

    /** Biografia, Telegram e a sigla do partido antes do nome (Configurações). */
    @Transactional
    public ProfileResult saveSettings(Player player, UUID commandId, String worldId, String bio, String telegram,
            boolean showPartyPrefix) {
        String cleanBio = bio == null || bio.isBlank() ? null : bio.strip();
        String cleanTelegram = telegram == null || telegram.isBlank() ? null : telegram.strip().replaceFirst("^@", "");
        String argument = Objects.hash(cleanBio, cleanTelegram, showPartyPrefix) + "";
        Optional<ProfileResult> duplicate = duplicate(player, commandId, WorldCommand.PROFILE_SETTINGS, worldId,
                argument, player.id());
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        WorldPlayer me = lockActive(player, worldId);
        Map<String, String> problems = new LinkedHashMap<>();
        int bioMax = rules.profile().bioMax();
        if (cleanBio != null && cleanBio.length() > bioMax) {
            problems.put("bio", "até " + bioMax + " caracteres");
        }
        if (cleanTelegram != null && !TELEGRAM.matcher(cleanTelegram).matches()) {
            problems.put("telegram", "de 5 a 32 letras, números ou _, começando por letra");
        }
        if (!problems.isEmpty()) {
            throw new InvalidCommandException("Comando inválido", problems);
        }
        me.profileSettings(cleanBio, cleanTelegram, showPartyPrefix);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.PROFILE_SETTINGS, worldId, argument,
                OffsetDateTime.now(clock)));
        players.flush();
        return new ProfileResult(commandId, WorldCommandResult.Status.APPLIED,
                profile(player.id(), worldId, player.id()));
    }

    /** Bloqueia ou desbloqueia: quem foi bloqueado não manda mensagem privada a quem bloqueou. */
    @Transactional
    public ProfileResult block(Player player, UUID commandId, String worldId, String accountId, boolean blocked) {
        String argument = accountId + ":" + blocked;
        Optional<ProfileResult> duplicate = duplicate(player, commandId, WorldCommand.BLOCK_PLAYER, worldId,
                argument, accountId);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        lockActive(player, worldId);
        if (accountId.equals(player.id())) {
            throw new InvalidCommandException("Comando inválido", Map.of("accountId", "não dá para bloquear você"));
        }
        players.findById(new WorldPlayerKey(worldId, accountId))
                .orElseThrow(() -> new ResourceNotFoundException("Jogador não encontrado neste mundo: " + accountId));
        PlayerBlock.Key key = new PlayerBlock.Key(worldId, player.id(), accountId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (blocked && !blocks.existsById(key)) {
            blocks.save(new PlayerBlock(worldId, player.id(), accountId, now));
        } else if (!blocked) {
            blocks.deleteById(key);
        }
        blocks.flush();
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.BLOCK_PLAYER, worldId, argument, now));
        return new ProfileResult(commandId, WorldCommandResult.Status.APPLIED,
                profile(player.id(), worldId, accountId));
    }

    /**
     * Botão Telegram de quem não cadastrou o nome: manda a mensagem privada
     * automática pedindo o nome (regras e espera das mensagens privadas).
     */
    @Transactional
    public MessageService.InboxResult askTelegram(Player player, UUID commandId, String worldId, String accountId) {
        players.findById(new WorldPlayerKey(worldId, accountId))
                .filter(p -> p.getTelegram() != null)
                .ifPresent(p -> {
                    throw new InvalidCommandException("Comando inválido",
                            Map.of("accountId", "esse jogador já mostra o Telegram no perfil"));
                });
        return messages.send(player, commandId, worldId, accountId, TELEGRAM_REQUEST);
    }

    // ----------------------------------------------------------- históricos

    /** Um histórico do perfil (Oyuncu Profili, informações detalhadas e guerra). */
    @Transactional(readOnly = true)
    public History history(String worldId, String accountId, HistoryKind kind) {
        World world = playerService.require(worldId);
        WorldPlayer them = players.findById(new WorldPlayerKey(worldId, accountId))
                .orElseThrow(() -> new ResourceNotFoundException("Jogador não encontrado neste mundo: " + accountId));
        int limit = rules.profile().historyLimit();
        OffsetDateTime now = OffsetDateTime.now(clock);
        return switch (kind) {
            case XP -> new History(kind.name(), xpGains.findByWorldIdAndAccountIdAndGainedAtGreaterThanEqualOrderByGainedAtDesc(
                    worldId, accountId, now.minusHours(rules.player().xpHistoryHours())).stream()
                    .map(g -> new XpLine(g.getSource(), g.getAmount(), g.getGainedAt())).toList(), null);
            case PARTIDOS -> new History(kind.name(), partyHistory(worldId, accountId, limit), null);
            case DOACOES -> {
                List<DonationLine> all = donations(worldId, accountId);
                yield new History(kind.name(), all.stream().limit(limit).toList(),
                        all.stream().mapToLong(DonationLine::money).sum());
            }
            case GUERRAS -> new History(kind.name(), warHistory(world, accountId), null);
            case ARTIGOS -> new History(kind.name(), articles.findByWorldIdAndAuthorAccountIdOrderByCreatedAtDesc(
                    worldId, accountId, org.springframework.data.domain.PageRequest.of(0, limit)).stream()
                    .map(a -> new ArticleLine(a.getId(), a.getTitle(), a.getScore(), a.getCreatedAt())).toList(),
                    null);
            case FABRICAS -> new History(kind.name(), factories.findByWorldIdAndOwnerAccountIdOrderByCreatedAt(
                    worldId, them.getAccountId()).stream().limit(limit)
                    .map(f -> new FactoryLine(f.getId(), f.getType().name(), f.getLevel(),
                            new Place(f.getProvinceId(), playerService.provinceName(world, f.getProvinceId())),
                            f.getCreatedAt()))
                    .toList(), null);
        };
    }

    private List<PartyLine> partyHistory(String worldId, String accountId, int limit) {
        List<WorldEvent> found = events.findByWorldIdAndEventTypeInOrderBySeqDesc(worldId, List.of(
                WorldEvent.PARTY_FOUNDED, WorldEvent.PARTY_JOINED, WorldEvent.PARTY_LEFT,
                WorldEvent.PARTY_REQUEST_ANSWERED, WorldEvent.PARTY_KICKED));
        List<String[]> lines = new ArrayList<>();
        for (WorldEvent event : found) {
            Map<String, Object> data = data(event);
            String partyId = Objects.toString(data.get("partyId"), null);
            String action = switch (event.getEventType()) {
                case WorldEvent.PARTY_FOUNDED -> accountId.equals(event.getAccountId()) ? "FUNDOU" : null;
                case WorldEvent.PARTY_JOINED -> accountId.equals(event.getAccountId()) ? "ENTROU" : null;
                case WorldEvent.PARTY_LEFT -> accountId.equals(event.getAccountId()) ? "SAIU" : null;
                case WorldEvent.PARTY_REQUEST_ANSWERED -> accountId.equals(data.get("accountId"))
                        && Boolean.TRUE.equals(data.get("approved")) ? "ENTROU" : null;
                case WorldEvent.PARTY_KICKED -> accountId.equals(data.get("accountId")) ? "EXPULSO" : null;
                default -> null;
            };
            if (action != null && partyId != null) {
                lines.add(new String[] {action, partyId, event.getOccurredAt().toString()});
                if (lines.size() >= limit) {
                    break;
                }
            }
        }
        Map<String, String> names = parties.findAllById(lines.stream().map(l -> l[1]).distinct().toList()).stream()
                .collect(Collectors.toMap(Party::getId, Party::getName));
        return lines.stream().map(l -> new PartyLine(l[0], new Place(l[1], names.getOrDefault(l[1], l[1])),
                OffsetDateTime.parse(l[2]))).toList();
    }

    /** Doações aos tesouros das províncias, da mais nova à mais antiga. */
    private List<DonationLine> donations(String worldId, String accountId) {
        World world = playerService.require(worldId);
        return events.findByWorldIdAndAccountIdAndEventTypeOrderBySeqDesc(worldId, accountId,
                WorldEvent.PROVINCE_DONATION).stream().map(event -> {
                    Map<String, Object> data = data(event);
                    String provinceId = Objects.toString(data.get("provinceId"), null);
                    Map<String, Long> resources = new LinkedHashMap<>();
                    data.forEach((key, value) -> {
                        if (!key.equals("provinceId") && !key.equals("money") && value instanceof Number n) {
                            resources.put(key, n.longValue());
                        }
                    });
                    long money = data.get("money") instanceof Number n ? n.longValue() : 0;
                    return new DonationLine(provinceId == null ? null
                            : new Place(provinceId, playerService.provinceName(world, provinceId)), money, resources,
                            event.getOccurredAt());
                }).toList();
    }

    private List<WarLine> warHistory(World world, String accountId) {
        List<WarParticipant> mine = participants.findRealWars(world.getId(), accountId).stream()
                .limit(rules.profile().warHistoryLimit()).toList();
        Map<String, com.warzation.domain.military.War> byId = wars.findAllById(mine.stream()
                .map(WarParticipant::getWarId).toList()).stream()
                .collect(Collectors.toMap(com.warzation.domain.military.War::getId, Function.identity()));
        Map<String, String> countryNames = countries.findByWorldId(world.getId()).stream()
                .collect(Collectors.toMap(WorldCountry::getId, WorldCountry::getName));
        Function<String, Place> country = id -> id == null ? null : new Place(id, countryNames.getOrDefault(id, id));
        return mine.stream().filter(p -> byId.containsKey(p.getWarId())).map(p -> {
            com.warzation.domain.military.War w = byId.get(p.getWarId());
            return new WarLine(w.getId(), w.getKind().name(), country.apply(w.getAttackerCountryId()),
                    country.apply(w.getDefenderCountryId()),
                    w.getTargetProvinceId() == null ? null
                            : new Place(w.getTargetProvinceId(),
                                    playerService.provinceName(world, w.getTargetProvinceId())),
                    p.getSide().name(), p.getDamage(), p.getHits(),
                    w.getResult() == null ? null : w.getResult().name(), p.getLastHitAt(), w.getClosedAt());
        }).toList();
    }

    /**
     * Dano recente: soma do dano do jogador nas guerras em que golpeou nos
     * últimos dias (provisório: a wiki não diz o que o número mede).
     */
    private long recentDamage(String worldId, String accountId, OffsetDateTime now) {
        OffsetDateTime since = now.minusDays(rules.profile().recentDamageDays());
        return participants.findRealWars(worldId, accountId).stream()
                .filter(p -> p.getLastHitAt() != null && !p.getLastHitAt().isBefore(since))
                .mapToLong(WarParticipant::getDamage).sum();
    }

    private King king(Map<String, WorldCountry> countryById, String accountId, Function<String, Place> country,
            OffsetDateTime now) {
        return countryById.values().stream()
                .filter(c -> c.getGovernmentForm() == GovernmentForm.MONARQUIA_CONSTITUCIONAL)
                .filter(c -> accountId.equals(c.getHeadAccountId()))
                .findFirst()
                .map(c -> new King(country.apply(c.getId()), c.getCrownedAt() == null ? null
                        : java.time.Duration.between(c.getCrownedAt(), now).toDays()))
                .orElse(null);
    }

    private Map<String, Object> data(WorldEvent event) {
        if (event.getData() == null) {
            return Map.of();
        }
        try {
            return json.readValue(event.getData(), new TypeReference<Map<String, Object>>() { });
        } catch (Exception e) {
            return Map.of();
        }
    }

    private Optional<ProfileResult> duplicate(Player player, UUID commandId, String type, String worldId,
            String argument, String profileOf) {
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isEmpty()) {
            return Optional.empty();
        }
        if (!previous.get().sameAction(player.id(), type, worldId, argument)) {
            throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
        }
        return Optional.of(new ProfileResult(commandId, WorldCommandResult.Status.DUPLICATE,
                profile(player.id(), worldId, profileOf)));
    }

    private WorldPlayer lockActive(Player player, String worldId) {
        return players.findByIdForUpdate(worldId, player.id())
                .filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
    }

    /** Busca jogadores ativos do mundo pelo nome (parte do nome, sem diferenciar maiúsculas). */
    @Transactional(readOnly = true)
    public List<Found> search(String worldId, String text) {
        playerService.require(worldId);
        String query = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) {
            return List.of();
        }
        List<WorldPlayer> active = players.findActive(worldId);
        Map<String, String> names = accounts.findAllById(active.stream().map(WorldPlayer::getAccountId).toList())
                .stream().collect(Collectors.toMap(Account::getId, Account::getName));
        Map<String, String> countryNames = countries.findByWorldId(worldId).stream()
                .collect(Collectors.toMap(WorldCountry::getId, WorldCountry::getName));
        return active.stream()
                .filter(p -> names.getOrDefault(p.getAccountId(), "").toLowerCase(Locale.ROOT).contains(query))
                .sorted(Comparator.comparing((WorldPlayer p) -> names.get(p.getAccountId()),
                        String.CASE_INSENSITIVE_ORDER))
                .limit(SEARCH_LIMIT)
                .map(p -> new Found(p.getAccountId(), names.get(p.getAccountId()), p.getLevel(),
                        new Place(p.getCitizenshipCountryId(), countryNames.get(p.getCitizenshipCountryId()))))
                .toList();
    }

    /** Posição no ranking mundial pelo XP total, entre os jogadores ativos (1 = mais XP). */
    private long rank(String worldId, WorldPlayer them) {
        long mine = totalXp(them);
        return 1 + players.findActive(worldId).stream()
                .filter(p -> !p.getAccountId().equals(them.getAccountId()))
                .filter(p -> totalXp(p) > mine)
                .count();
    }

    private long totalXp(WorldPlayer player) {
        return rules.progression().totalTo(player.getLevel()) + player.getXp();
    }

    private List<Office> offices(String worldId, String accountId, Map<String, WorldCountry> countryById,
            Function<String, Place> country, Function<String, Place> province) {
        List<Office> offices = new ArrayList<>();
        for (WorldCountry c : countryById.values().stream()
                .sorted(Comparator.comparing(WorldCountry::getId)).toList()) {
            if (accountId.equals(c.getHeadAccountId())) {
                offices.add(new Office("CHEFE_DE_ESTADO", null, country.apply(c.getId()), null));
            }
            if (accountId.equals(c.getPrimeMinisterAccountId())) {
                offices.add(new Office("PRIMEIRO_MINISTRO", null, country.apply(c.getId()), null));
            }
        }
        cabinet.findByWorldIdAndAccountId(worldId, accountId).ifPresent(m ->
                offices.add(new Office("MINISTRO", m.getRole().name(), country.apply(m.getCountryId()), null)));
        governors.findByWorldId(worldId).stream()
                .filter(g -> accountId.equals(g.getAccountId()))
                .sorted(Comparator.comparing(g -> g.getProvinceId()))
                .forEach(g -> offices.add(new Office("GOVERNADOR", null, null, province.apply(g.getProvinceId()))));
        seats.findByWorldIdAndAccountId(worldId, accountId).stream()
                .map(seat -> seat.getCountryId())
                .filter(Objects::nonNull)
                .distinct()
                .forEach(id -> offices.add(new Office("DEPUTADO", null, country.apply(id), null)));
        return offices;
    }

    private static PartyInfo partyInfo(Party party, PartyRole role) {
        return new PartyInfo(party.getId(), party.getName(), party.getAcronym(), role == PartyRole.LIDER);
    }
}
