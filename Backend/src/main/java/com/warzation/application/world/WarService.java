package com.warzation.application.world;

import com.warzation.application.CommandConflictException;
import com.warzation.application.ResourceNotFoundException;
import com.warzation.application.map.ProvinceGraph;
import com.warzation.application.map.ScenarioCatalog;
import com.warzation.application.player.Player;
import com.warzation.application.rules.GameRules;
import com.warzation.application.rules.GameRulesFile;
import com.warzation.domain.economy.Resource;
import com.warzation.domain.military.ArmyUnit;
import com.warzation.domain.military.ArmyUnitRepository;
import com.warzation.domain.military.War;
import com.warzation.domain.military.WarParticipant;
import com.warzation.domain.military.WarParticipantRepository;
import com.warzation.domain.military.WarRepository;
import com.warzation.domain.politics.Bill;
import com.warzation.domain.politics.BillKind;
import com.warzation.domain.politics.BillRepository;
import com.warzation.domain.politics.CabinetMemberRepository;
import com.warzation.domain.politics.CabinetRole;
import com.warzation.domain.politics.ProvinceGovernor;
import com.warzation.domain.politics.ProvinceGovernorRepository;
import com.warzation.domain.province.BuildingMath;
import com.warzation.domain.province.BuildingType;
import com.warzation.domain.skill.PlayerClass;
import com.warzation.domain.skill.Skill;
import com.warzation.domain.world.Account;
import com.warzation.domain.world.AccountRepository;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldCommand;
import com.warzation.domain.world.WorldCommandRepository;
import com.warzation.domain.world.WorldCountry;
import com.warzation.domain.world.WorldCountryRepository;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldKey;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import com.warzation.domain.world.WorldProvince;
import com.warzation.domain.world.WorldProvinceRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Guerra de conquista (Docs/01, seção 9.3, página Savaş Mekaniği): a lei
 * Autorização de guerra abre a guerra entre uma província do país e uma
 * vizinha de outro; 30 minutos de preparação e 24 horas de luta, em que cada
 * jogador na zona de guerra golpeia com o exército principal. Vence o lado
 * com mais dano; o atacante leva a província.
 */
@Service
public class WarService {

    public record Country(String id, String name) {
    }

    public record Fighter(String accountId, String name, War.Side side, long damage, int hits) {
    }

    public record WarView(String id, War.Kind kind, Country attacker, Country defender,
            PlayerView.Place attackerProvince, PlayerView.Place targetProvince, OffsetDateTime declaredAt,
            OffsetDateTime startsAt, OffsetDateTime endsAt, long attackDamage, long defenseDamage, War.Result result,
            /** Lado do jogador, fixo depois do primeiro golpe; nulo se ainda não lutou. */
            War.Side mySide, long myDamage, List<Fighter> top,
            /** País que propôs cessar-fogo, pendente; nulo se não há proposta. */
            String ceasefireBy,
            /** País que o jogador representa nesta guerra (chefe de Estado ou Relações Exteriores); nulo se nenhum. */
            String negotiatorFor) {
    }

    public record WarsView(List<WarView> active, List<WarView> recent,
            /** Quando o próximo ataque grátis fica pronto; nulo se já está. */
            OffsetDateTime freeAttackReadyAt, int attackHpCost,
            /** Onde o jogador está (ou para onde viaja). */
            PlayerView.Place location,
            /** Guerra automática ou operação em curso; nulo se nenhuma. */
            AutoView auto,
            /** Operação militar aberta na província onde o jogador está; nula se ninguém abriu. */
            OperationView operation, int pills,
            /** País do jogador: felicidade e por que não pode abrir revolta (nulo se pode); nulo sem cidadania. */
            CountryMood country,
            /** Guerras de evento abertas e as últimas encerradas. */
            List<EventView> events) {
    }

    public record CountryMood(String id, String name, Happiness.View happiness, int revoltBelow,
            String revoltProblem) {
    }

    /** Modo da guerra automática (Docs/01, seção 9.4). */
    public enum AutoMode { NORMAL, FOCO_TOTAL }

    public record AutoView(String warId, War.Kind kind, War.Side side, String mode, PlayerView.Place province,
            OffsetDateTime nextAt, OffsetDateTime until) {
    }

    /** Guerra de evento na tela de guerras (Docs/01, seção 9.4). */
    public record EventView(String id, String name, String attackLabel, String defenseLabel, OffsetDateTime endsAt,
            long attackDamage, long defenseDamage, int xpMultiplier, long prizeMoney, War.Result result,
            OffsetDateTime closedAt, War.Side mySide, long myDamage, List<Fighter> top) {
    }

    public record OperationView(String id, PlayerView.Place province, OffsetDateTime endsAt, long damage,
            long myDamage, List<Fighter> top) {
    }

    public record Hit(long damage, long xp, boolean free, Map<String, Long> casualties) {
    }

    public record AttackResult(UUID commandId, WorldCommandResult.Status status, Hit hit, WarsView wars) {
    }

    public record Target(String provinceId, String provinceName, String countryId, String countryName) {
    }

    public record Front(PlayerView.Place province, List<Target> targets) {
    }

    @org.springframework.beans.factory.annotation.Autowired
    private XpLog xpLog;

    private final WarRepository wars;
    private final WarParticipantRepository participants;
    private final WorldProvinceRepository provinces;
    private final WorldCountryRepository countries;
    private final WorldPlayerRepository players;
    private final AccountRepository accounts;
    private final ProvinceGovernorRepository governors;
    private final CabinetMemberRepository cabinet;
    private final BillRepository bills;
    private final ArmyService army;
    private final ArmyUnitRepository units;
    private final EventWarService eventWars;
    private final IndexService indices;
    private final PartyPerks partyPerks;
    private final Offices offices;
    private final ProvinceTransfers transfers;
    private final ScenarioCatalog scenarios;
    private final PlayerService playerService;
    private final WorldCommandRepository commands;
    private final WorldEventLog eventLog;
    private final GameRules rules;
    private final Clock clock;
    private final Happiness happiness;
    private final IndependenceWar independenceWar;
    private final com.warzation.domain.politics.EmbargoRepository embargoes;
    private final BillResolver billResolver;
    private final WarRoomService warRoom;

    public WarService(WarRepository wars, WarParticipantRepository participants, WorldProvinceRepository provinces,
            WorldCountryRepository countries, WorldPlayerRepository players, AccountRepository accounts,
            ProvinceGovernorRepository governors, CabinetMemberRepository cabinet, BillRepository bills,
            ArmyService army, ArmyUnitRepository units, IndexService indices, PartyPerks partyPerks, Offices offices,
            EventWarService eventWars,
            ProvinceTransfers transfers, ScenarioCatalog scenarios, PlayerService playerService,
            WorldCommandRepository commands, WorldEventLog eventLog, GameRules rules, Clock clock,
            Happiness happiness, BillResolver billResolver,
            @org.springframework.context.annotation.Lazy IndependenceWar independenceWar,
            com.warzation.domain.politics.EmbargoRepository embargoes, WarRoomService warRoom) {
        this.warRoom = warRoom;
        this.embargoes = embargoes;
        this.independenceWar = independenceWar;
        this.happiness = happiness;
        this.billResolver = billResolver;
        this.wars = wars;
        this.participants = participants;
        this.provinces = provinces;
        this.countries = countries;
        this.players = players;
        this.accounts = accounts;
        this.governors = governors;
        this.cabinet = cabinet;
        this.bills = bills;
        this.army = army;
        this.units = units;
        this.indices = indices;
        this.eventWars = eventWars;
        this.partyPerks = partyPerks;
        this.offices = offices;
        this.transfers = transfers;
        this.scenarios = scenarios;
        this.playerService = playerService;
        this.commands = commands;
        this.eventLog = eventLog;
        this.rules = rules;
        this.clock = clock;
    }

    // ------------------------------------------------------------- declaração

    /** Por que o país não pode declarar esta guerra agora; vazio se pode. */
    public Optional<String> problem(World world, WorldCountry country, String attackerProvinceId,
            String targetProvinceId, String ignoreBillId, OffsetDateTime now) {
        String worldId = world.getId();
        WorldProvince from = provinces.findById(new WorldKey(worldId, attackerProvinceId)).orElse(null);
        WorldProvince target = provinces.findById(new WorldKey(worldId, targetProvinceId)).orElse(null);
        if (from == null || !country.getId().equals(from.getCountryId())) {
            return Optional.of("a província atacante precisa ser do país");
        }
        if (target == null || country.getId().equals(target.getCountryId())) {
            return Optional.of("o alvo precisa ser província de outro país");
        }
        if (!graph(world).areAdjacent(attackerProvinceId, targetProvinceId)) {
            return Optional.of("o alvo precisa fazer fronteira com a província atacante");
        }
        WorldCountry defender = countries.findById(new WorldKey(worldId, target.getCountryId())).orElseThrow();
        if (defender.isAwaitingFounding()) {
            return Optional.of("não se declara guerra contra província independente");
        }
        if (atPeace(country, now) || atPeace(defender, now)) {
            return Optional.of("a província está em paz depois da independência");
        }
        if (country.getRevoltWonAt() != null && now.isBefore(country.getRevoltWonAt()
                .plus(rules.gameMinutes(rules.military().revoltWarBlockHours() * 60L)))) {
            return Optional.of("depois de uma revolta vencida, 48 horas sem declarar guerra de conquista");
        }
        boolean warOpen = wars.findByWorldIdAndClosedAtIsNullOrderByEndsAt(worldId).stream()
                .anyMatch(w -> w.getAttackerCountryId().equals(country.getId())
                        && w.getTargetProvinceId().equals(targetProvinceId));
        if (warOpen) {
            return Optional.of("já há guerra do país contra esta província");
        }
        boolean pending = bills.findByWorldIdAndStatus(worldId, Bill.Status.ABERTO).stream()
                .filter(b -> !b.getId().equals(ignoreBillId))
                .filter(b -> b.getKind() == BillKind.AUTORIZACAO_DE_GUERRA
                        && b.getCountryId().equals(country.getId()))
                .anyMatch(b -> b.getParams() != null && b.getParams().endsWith(":" + targetProvinceId));
        if (pending) {
            return Optional.of("já há autorização de guerra contra esta província em votação");
        }
        return Optional.empty();
    }

    /** A lei passou: a guerra entra em preparação. Sem efeito se uma das províncias mudou de dono. */
    public boolean declare(World world, WorldCountry country, Bill bill, OffsetDateTime at) {
        String[] parts = bill.getParams().split(":", 2);
        if (problem(world, country, parts[0], parts[1], bill.getId(), at).isPresent()) {
            return false;
        }
        GameRulesFile.Military military = rules.military();
        String defender = provinces.findById(new WorldKey(world.getId(), parts[1])).orElseThrow().getCountryId();
        OffsetDateTime starts = at.plus(rules.gameMinutes(military.warPreparationMinutes()));
        War war = wars.save(new War(UUID.randomUUID().toString(), world.getId(), War.Kind.CONQUISTA, country.getId(),
                defender, parts[0], parts[1], at, starts, starts.plus(rules.gameMinutes(military.warHours() * 60L))));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("warId", war.getId());
        data.put("attacker", country.getId());
        data.put("defender", defender);
        data.put("from", parts[0]);
        data.put("target", parts[1]);
        eventLog.record(world.getId(), WorldEvent.WAR_DECLARED, null, null, at, data);
        return true;
    }

    /** Frentes para a lei: cada província do país com as vizinhas de outros países que podem ser alvo. */
    public List<Front> options(World world, WorldCountry country) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (atPeace(country, now)) {
            return List.of();
        }
        Map<String, WorldProvince> byId = provinces.findByWorldId(world.getId()).stream()
                .collect(Collectors.toMap(WorldProvince::getId, Function.identity()));
        Map<String, WorldCountry> countryById = countries.findByWorldId(world.getId()).stream()
                .collect(Collectors.toMap(WorldCountry::getId, Function.identity()));
        ProvinceGraph graph = graph(world);
        List<Front> fronts = new ArrayList<>();
        byId.values().stream().filter(p -> country.getId().equals(p.getCountryId()))
                .sorted(Comparator.comparing(WorldProvince::getId)).forEach(own -> {
                    List<Target> targets = graph.neighbours(own.getId()).stream().sorted()
                            .map(byId::get).filter(Objects::nonNull)
                            .filter(p -> !country.getId().equals(p.getCountryId()))
                            .filter(p -> {
                                WorldCountry other = countryById.get(p.getCountryId());
                                return other != null && !other.isAwaitingFounding() && !atPeace(other, now);
                            })
                            .map(p -> new Target(p.getId(), transfers.provinceNameOf(world.getId(), p.getId()),
                                    p.getCountryId(), countryById.get(p.getCountryId()).getName()))
                            .toList();
                    if (!targets.isEmpty()) {
                        fronts.add(new Front(place(world.getId(), own.getId()), targets));
                    }
                });
        return fronts;
    }

    /** "Parnaíba contra Sobral (Ceará)". */
    public String subject(String worldId, Bill bill) {
        String[] parts = bill.getParams() == null ? new String[0] : bill.getParams().split(":", 2);
        if (parts.length < 2) {
            return null;
        }
        String owner = provinces.findById(new WorldKey(worldId, parts[1])).map(WorldProvince::getCountryId)
                .flatMap(id -> countries.findById(new WorldKey(worldId, id))).map(WorldCountry::getName).orElse("");
        return transfers.provinceNameOf(worldId, parts[0]) + " contra " + transfers.provinceNameOf(worldId, parts[1])
                + (owner.isEmpty() ? "" : " (" + owner + ")");
    }

    // --------------------------------------------------------------- consulta

    @Transactional
    public WarsView view(Player player, String worldId) {
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldPlayer me = players.findByIdForUpdate(worldId, player.id()).filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
        playerService.settle(me, now);
        settleDue(world, now);
        return view(world, me, now);
    }

    private WarsView view(World world, WorldPlayer me, OffsetDateTime now) {
        String worldId = world.getId();
        Map<String, String> countryNames = countries.findByWorldId(worldId).stream()
                .collect(Collectors.toMap(WorldCountry::getId, WorldCountry::getName));
        Function<War, WarView> toView = war -> {
            List<WarParticipant> fighters = participants.findByWarIdOrderByDamageDesc(war.getId());
            List<WarParticipant> top = fighters.stream().limit(5).toList();
            Map<String, String> names = accounts.findAllById(top.stream().map(WarParticipant::getAccountId).toList())
                    .stream().collect(Collectors.toMap(Account::getId, Account::getName));
            WarParticipant my = fighters.stream().filter(f -> f.getAccountId().equals(me.getAccountId()))
                    .findFirst().orElse(null);
            return new WarView(war.getId(), war.getKind(),
                    new Country(war.getAttackerCountryId(), countryNames.get(war.getAttackerCountryId())),
                    new Country(war.getDefenderCountryId(), countryNames.get(war.getDefenderCountryId())),
                    place(worldId, war.getAttackerProvinceId()), place(worldId, war.getTargetProvinceId()),
                    war.getDeclaredAt(), war.getStartsAt(), war.getEndsAt(), war.getAttackDamage(),
                    war.getDefenseDamage(), war.getResult(), my == null ? null : my.getSide(),
                    my == null ? 0 : my.getDamage(),
                    top.stream().map(f -> new Fighter(f.getAccountId(), names.get(f.getAccountId()), f.getSide(),
                            f.getDamage(), f.getHits())).toList(),
                    war.getClosedAt() == null ? war.getCeasefireCountryId() : null,
                    war.getClosedAt() == null ? negotiatorFor(war, me.getAccountId()).orElse(null) : null);
        };
        List<War> open = wars.findByWorldIdAndClosedAtIsNullOrderByEndsAt(worldId);
        String location = me.locationAt(now);
        OperationView operation = openOperation(open, location, now).map(op -> {
            WarView v = toView.apply(op);
            return new OperationView(op.getId(), v.targetProvince(), op.getEndsAt(), op.getAttackDamage(),
                    v.myDamage(), v.top());
        }).orElse(null);
        AutoView auto = null;
        if (me.getAutoWarId() != null) {
            War war = wars.findById(me.getAutoWarId()).orElse(null);
            if (war != null) {
                War.Side side = War.Side.valueOf(me.getAutoSide());
                auto = new AutoView(war.getId(), war.getKind(), side, me.getAutoMode(),
                        place(worldId, zoneOf(war, side)), me.getAutoNextAt(), me.getAutoUntil());
            }
        }
        CountryMood mood = null;
        if (me.getCitizenshipCountryId() != null) {
            WorldCountry mine = countries.findById(new WorldKey(worldId, me.getCitizenshipCountryId())).orElse(null);
            if (mine != null) {
                mood = new CountryMood(mine.getId(), mine.getName(), happiness.view(mine),
                        rules.military().revoltBelow(), revoltProblem(worldId, mine, now).orElse(null));
            }
        }
        List<War> eventRows = new java.util.ArrayList<>(open.stream().filter(w -> w.getKind() == War.Kind.EVENTO)
                .toList());
        eventRows.addAll(wars.findTop10ByWorldIdAndKindAndClosedAtIsNotNullOrderByClosedAtDesc(worldId,
                War.Kind.EVENTO).stream().limit(3).toList());
        List<EventView> events = eventRows.stream().flatMap(war -> eventWars.of(war.getId()).stream().map(event -> {
            WarView v = toView.apply(war);
            return new EventView(war.getId(), event.getName(), event.getAttackLabel(), event.getDefenseLabel(),
                    war.getEndsAt(), war.getAttackDamage(), war.getDefenseDamage(), event.getXpMultiplier(),
                    event.getPrizeMoney(), war.getResult(), war.getClosedAt(), v.mySide(), v.myDamage(), v.top());
        })).toList();
        return new WarsView(open.stream()
                .filter(w -> w.getKind() != War.Kind.OPERACAO && w.getKind() != War.Kind.EVENTO).map(toView)
                .toList(),
                wars.findTop10ByWorldIdAndKindInAndClosedAtIsNotNullOrderByClosedAtDesc(worldId,
                        List.of(War.Kind.CONQUISTA, War.Kind.REVOLTA, War.Kind.INDEPENDENCIA)).stream().map(toView)
                        .toList(),
                freeAttackReadyAt(me, now), rules.military().attackHpCost(), place(worldId, location), auto,
                operation, me.getPills(), mood, events);
    }

    private static Optional<War> openOperation(List<War> open, String provinceId, OffsetDateTime now) {
        return open.stream().filter(w -> w.getKind() == War.Kind.OPERACAO)
                .filter(w -> w.getTargetProvinceId().equals(provinceId) && now.isBefore(w.getEndsAt()))
                .findFirst();
    }

    private static String zoneOf(War war, War.Side side) {
        return side == War.Side.ATAQUE ? war.getAttackerProvinceId() : war.getTargetProvinceId();
    }

    // ----------------------------------------------------------------- golpe

    /**
     * Um golpe (Docs/01, seção 9.3): usa o ataque grátis da hora ou 100 HP;
     * dano pela fórmula da seção 9.2; XP de um décimo do dano; 9% de chance de
     * baixas, repostas pela reserva.
     */
    @Transactional
    public AttackResult attack(Player player, UUID commandId, String worldId, String warId, War.Side side) {
        String argument = warId + ":" + side;
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isPresent()) {
            if (!previous.get().sameAction(player.id(), WorldCommand.WAR_ATTACK, worldId, argument)) {
                throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
            }
            return new AttackResult(commandId, WorldCommandResult.Status.DUPLICATE, null, view(player, worldId));
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldPlayer me = players.findByIdForUpdate(worldId, player.id()).filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
        playerService.settle(me, now);
        settleDue(world, now);
        War war = lockFightable(worldId, warId);
        if (!war.isActiveAt(now)) {
            throw new WorldRuleException(WorldRuleException.Reason.WAR_NOT_ACTIVE,
                    war.getClosedAt() != null ? "A guerra acabou"
                            : "A guerra está em preparação até " + war.getStartsAt());
        }
        WarParticipant participant = participants.findById(new WarParticipant.Key(warId, player.id()))
                .orElse(null);
        if (participant != null && participant.getSide() != side) {
            throw new WorldRuleException(WorldRuleException.Reason.WAR_SIDE_LOCKED,
                    "Você já luta do lado " + participant.getSide());
        }
        requirePlace(me, war, side, now);
        long raw = army.power(worldId, player.id());
        if (raw <= 0) {
            throw new WorldRuleException(WorldRuleException.Reason.NO_ARMY,
                    "Sem soldado no exército principal não há golpe");
        }
        GameRulesFile.Military military = rules.military();
        boolean free = freeAttackReadyAt(me, now) == null;
        if (!free && me.getHp() < military.attackHpCost()) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_ENOUGH_HP,
                    "O golpe custa " + military.attackHpCost() + " HP e você tem " + me.getHp());
        }
        Hit hit = strike(war, me, side, raw, free ? Payment.FREE : Payment.HP, now);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.WAR_ATTACK, worldId, argument, now));
        return new AttackResult(commandId, WorldCommandResult.Status.APPLIED, hit, view(world, me, now));
    }

    private War lockFightable(String worldId, String warId) {
        return wars.findByIdForUpdate(warId)
                .filter(w -> w.getWorldId().equals(worldId) && w.getKind() != War.Kind.OPERACAO)
                .orElseThrow(() -> new ResourceNotFoundException("Guerra não encontrada: " + warId));
    }

    /**
     * Onde se luta: na conquista, na província do lado escolhido, sem viajar;
     * na revolta, só o cidadão do país, de qualquer lugar (Docs/01, seção 9.5).
     */
    private void requirePlace(WorldPlayer me, War war, War.Side side, OffsetDateTime now) {
        if (war.getKind() == War.Kind.INDEPENDENCIA || war.getKind() == War.Kind.EVENTO) {
            // Qualquer jogador luta, de qualquer lugar (na independência, a distância tira dano).
            return;
        }
        if (war.getKind() == War.Kind.REVOLTA) {
            if (!war.getAttackerCountryId().equals(me.getCitizenshipCountryId())) {
                throw new WorldRuleException(WorldRuleException.Reason.NOT_CITIZEN,
                        "Na revolta só luta quem é cidadão do país");
            }
            return;
        }
        requireZone(me, zoneOf(war, side), now);
    }

    private enum Payment { FREE, HP, NONE }

    /** Um golpe já autorizado: paga com o ataque grátis ou com HP, soma o dano, dá XP e sorteia as baixas. */
    private Hit strike(War war, WorldPlayer me, War.Side side, long raw, Payment payment, OffsetDateTime at) {
        GameRulesFile.Military military = rules.military();
        boolean free = payment == Payment.FREE;
        if (free) {
            me.useFreeAttack(at);
        } else if (payment == Payment.HP) {
            me.spendHp(military.attackHpCost());
        }
        String worldId = war.getWorldId();
        long damage = damage(worldId, war, me, side, Math.max(raw, military.minRawPower()), zoneOf(war, side), at);
        war.hit(side, damage);
        warRoom.recordDamage(war.getId(), side, damage, at);
        WarParticipant participant = participants.findById(new WarParticipant.Key(war.getId(), me.getAccountId()))
                .orElseGet(() -> participants.save(new WarParticipant(war.getId(), me.getAccountId(), side)));
        participant.hit(damage, at);
        long xp = Math.max(military.xpMin(), damage / military.xpDamageDivisor()) * eventWars.xpMultiplier(war);
        xpLog.gain(me, "GUERRA", xp, at);
        Map<String, Long> losses = casualties(worldId, me.getAccountId(),
                new Random(Objects.hash(war.getId(), me.getAccountId(), participant.getHits())));
        return new Hit(damage, xp, free, losses);
    }

    // ------------------------------------------------- automático e operação

    /**
     * Liga a guerra automática (Docs/01, seção 9.4): 24 horas de golpes
     * sozinhos, na zona de guerra do lado escolhido. NORMAL usa o grátis da
     * hora e mais um com HP; FOCO_TOTAL completa o HP com pílulas a cada 10
     * minutos. Substitui o automático ou a operação que estiver em curso.
     */
    @Transactional
    public WarsView startAuto(Player player, UUID commandId, String worldId, String warId, War.Side side,
            AutoMode mode) {
        String argument = warId + ":" + side + ":" + mode;
        if (duplicate(player, commandId, WorldCommand.WAR_AUTO, worldId, argument)) {
            return view(player, worldId);
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldPlayer me = lockMe(worldId, player);
        settleDue(world, now);
        War war = lockFightable(worldId, warId);
        if (war.getKind() == War.Kind.EVENTO) {
            throw new com.warzation.application.InvalidCommandException("Comando inválido",
                    Map.of("warId", "na guerra de evento os golpes são à mão"));
        }
        if (war.getClosedAt() != null || !now.isBefore(war.getEndsAt())) {
            throw new WorldRuleException(WorldRuleException.Reason.WAR_NOT_ACTIVE, "A guerra acabou");
        }
        participants.findById(new WarParticipant.Key(warId, player.id())).filter(p -> p.getSide() != side)
                .ifPresent(p -> {
                    throw new WorldRuleException(WorldRuleException.Reason.WAR_SIDE_LOCKED,
                            "Você já luta do lado " + p.getSide());
                });
        requirePlace(me, war, side, now);
        requireArmy(worldId, player);
        OffsetDateTime first = now.isBefore(war.getStartsAt()) ? war.getStartsAt() : now;
        me.startAuto(warId, side.name(), mode.name(), first,
                now.plus(rules.gameMinutes(rules.military().autoHours() * 60L)));
        catchUp(me, now);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.WAR_AUTO, worldId, argument, now));
        return view(world, me, now);
    }

    /**
     * Entra na operação militar da província onde está (Docs/01, seção 9.4):
     * por 24 horas, um golpe por hora com o ataque grátis; só XP, sem efeito
     * no mapa. A operação dura 7 dias; vencida, a próxima entrada abre outra.
     */
    @Transactional
    public WarsView joinOperation(Player player, UUID commandId, String worldId) {
        if (duplicate(player, commandId, WorldCommand.OPERATION_JOIN, worldId, "")) {
            return view(player, worldId);
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldPlayer me = lockMe(worldId, player);
        settleDue(world, now);
        if (me.getCitizenshipCountryId() == null) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_CITIZEN,
                    "Só cidadão de um país entra em operação militar");
        }
        String provinceId = me.getLocationProvinceId();
        requireZone(me, provinceId, now);
        requireArmy(worldId, player);
        War operation = openOperation(wars.findByWorldIdAndClosedAtIsNullOrderByEndsAt(worldId), provinceId, now)
                .orElseGet(() -> {
                    String owner = provinces.findById(new WorldKey(worldId, provinceId)).orElseThrow()
                            .getCountryId();
                    return wars.save(new War(UUID.randomUUID().toString(), worldId, War.Kind.OPERACAO, owner, owner,
                            provinceId, provinceId, now, now,
                            now.plus(rules.gameMinutes(rules.military().operationDays() * 24L * 60))));
                });
        me.startAuto(operation.getId(), War.Side.ATAQUE.name(), War.Kind.OPERACAO.name(), now,
                now.plus(rules.gameMinutes(rules.military().autoHours() * 60L)));
        catchUp(me, now);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.OPERATION_JOIN, worldId, "", now));
        return view(world, me, now);
    }

    /** Desliga a guerra automática ou sai da operação. */
    @Transactional
    public WarsView stopAuto(Player player, UUID commandId, String worldId) {
        if (duplicate(player, commandId, WorldCommand.WAR_AUTO_STOP, worldId, "")) {
            return view(player, worldId);
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldPlayer me = lockMe(worldId, player);
        me.stopAuto();
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.WAR_AUTO_STOP, worldId, "", now));
        return view(world, me, now);
    }

    /**
     * Dá os golpes automáticos que venceram até {@code until}, na ordem,
     * com o HP e as pílulas de cada instante. Para sozinho no fim das 24
     * horas, no fim da guerra, se o jogador sai da zona ou fica sem exército.
     * Chamado com o jogador bloqueado, antes de aplicar o tempo até agora.
     */
    void catchUp(WorldPlayer me, OffsetDateTime until) {
        if (me.getAutoWarId() == null) {
            return;
        }
        War war = wars.findByIdForUpdate(me.getAutoWarId()).orElse(null);
        if (war == null) {
            me.stopAuto();
            return;
        }
        GameRulesFile.Military military = rules.military();
        boolean operation = war.getKind() == War.Kind.OPERACAO;
        boolean focus = AutoMode.FOCO_TOTAL.name().equals(me.getAutoMode());
        War.Side side = War.Side.valueOf(me.getAutoSide());
        String zone = zoneOf(war, side);
        int maxHp = rules.world().maxHp();
        OffsetDateTime at = me.getAutoNextAt();
        while (at != null && !at.isAfter(until)) {
            if (!at.isBefore(me.getAutoUntil()) || war.getClosedAt() != null || !at.isBefore(war.getEndsAt())) {
                me.stopAuto();
                return;
            }
            playerService.settleAt(me, at);
            long raw = army.power(war.getWorldId(), me.getAccountId());
            boolean placed = war.getKind() == War.Kind.INDEPENDENCIA
                    || (war.getKind() == War.Kind.REVOLTA
                            ? war.getAttackerCountryId().equals(me.getCitizenshipCountryId())
                            : !me.isTravelingAt(at) && zone.equals(me.getLocationProvinceId()));
            if (!placed || raw <= 0) {
                me.stopAuto();
                return;
            }
            OffsetDateTime freeReady = freeAttackReadyAt(me, at);
            if (freeReady == null) {
                strike(war, me, side, raw, Payment.FREE, at);
            } else if (!operation) {
                int cost = military.attackHpCost();
                if (focus && me.getHp() < cost && me.getPills() >= cost - me.getHp()) {
                    me.usePills(cost - me.getHp(), maxHp, at);
                }
                if (me.getHp() >= cost) {
                    strike(war, me, side, raw, Payment.HP, at);
                }
            }
            if (operation) {
                // Na operação só o grátis golpeia; usado à mão, o golpe espera o próximo.
                at = freeReady == null ? at.plus(rules.gameMinutes(military.operationHitMinutes())) : freeReady;
            } else {
                at = at.plus(rules.gameMinutes(focus ? military.autoFocusMinutes() : military.autoNormalMinutes()));
            }
            me.scheduleAuto(at);
        }
    }

    private boolean duplicate(Player player, UUID commandId, String type, String worldId, String argument) {
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isPresent() && !previous.get().sameAction(player.id(), type, worldId, argument)) {
            throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
        }
        return previous.isPresent();
    }

    private WorldPlayer lockMe(String worldId, Player player) {
        WorldPlayer me = players.findByIdForUpdate(worldId, player.id()).filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
        playerService.settle(me, OffsetDateTime.now(clock));
        return me;
    }

    private void requireZone(WorldPlayer me, String zone, OffsetDateTime now) {
        if (me.isTravelingAt(now) || !zone.equals(me.getLocationProvinceId())) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_IN_WAR_ZONE,
                    "Para lutar aqui, esteja em " + transfers.provinceNameOf(me.getWorldId(), zone));
        }
    }

    private void requireArmy(String worldId, Player player) {
        if (army.power(worldId, player.id()) <= 0) {
            throw new WorldRuleException(WorldRuleException.Reason.NO_ARMY,
                    "Sem soldado no exército principal não há golpe");
        }
    }

    /**
     * Dano = poder bruto × (1 + aditivos) × (1 + índice militar da zona) ×
     * (1 + QG do partido). Aditivos: +3% por nível acima do 1, Quartel,
     * Técnicas de Guerra e o Ministro da Defesa nas guerras do próprio país.
     * A classe multiplica depois do índice militar (Militar em toda guerra;
     * Rebelde só do lado rebelde de revolta e independência). Nação entra com
     * esse sistema.
     */
    long damage(String worldId, War war, WorldPlayer me, War.Side side, long raw, String zone,
            OffsetDateTime now) {
        GameRulesFile.Military military = rules.military();
        GameRulesFile.Skills skills = rules.skills();
        long additive = (long) Math.max(0, me.getLevel() - 1) * military.levelDamageBp()
                + (long) me.skillAt(Skill.QUARTEL, now) * skills.quartelPowerBp()
                + (long) me.skillAt(Skill.TECNICAS_DE_GUERRA, now) * skills.tecnicasDamageBp();
        boolean defenseMinister = offices.ministryOf(worldId, me.getAccountId())
                .filter(m -> m.role() == CabinetRole.DEFESA)
                .filter(m -> war.getKind() == War.Kind.CONQUISTA && war.sideOf(m.countryId()) != null).isPresent();
        if (defenseMinister) {
            additive += military.defenseMinisterBp();
        }
        // A guerra de evento não está no mapa: sem índice militar de zona.
        long armyBp = war.getKind() == War.Kind.EVENTO ? 0
                : indices.militaryBp(indices.of(worldId, zone, BuildingType.BASE_MILITAR));
        long partyBp = partyPerks.damageBp(me, now);
        long damage = raw * (10_000 + additive) / 10_000;
        damage = damage * (10_000 + armyBp) / 10_000;
        damage = damage * (10_000 + classDamageBp(war, me, side)) / 10_000;
        damage = damage * (10_000 + partyBp) / 10_000;
        if (war.getKind() == War.Kind.INDEPENDENCIA) {
            damage = damage * (10_000 - distanceBp(war, me, now)) / 10_000;
        }
        return damage;
    }

    /** Bônus de dano da classe (Docs/01, seção 9; página Sınıf Sistemi). */
    long classDamageBp(War war, WorldPlayer me, War.Side side) {
        GameRulesFile.Classes classes = rules.classes();
        if (me.hasClass(PlayerClass.MILITAR)) {
            return classes.militaryDamageBp();
        }
        boolean rebelWar = war.getKind() == War.Kind.REVOLTA || war.getKind() == War.Kind.INDEPENDENCIA;
        if (me.hasClass(PlayerClass.REBELDE) && rebelWar && side == War.Side.ATAQUE) {
            return classes.rebelDamageBp();
        }
        return 0;
    }

    /**
     * Penalidade da distância na guerra de independência (Docs/01, seção
     * 9.6): da cidade principal de onde o jogador está à da província em
     * guerra, em linha reta; em viagem, a maior.
     */
    long distanceBp(War war, WorldPlayer me, OffsetDateTime at) {
        GameRulesFile.Military military = rules.military();
        List<Integer> bands = military.independenceDistanceKm();
        List<Integer> penalties = military.independenceDistanceBp();
        int worst = penalties.get(penalties.size() - 1);
        if (me.isTravelingAt(at)) {
            return worst;
        }
        if (me.getLocationProvinceId().equals(war.getTargetProvinceId())) {
            return 0;
        }
        var scenario = scenarios.get(playerService.require(war.getWorldId()).getScenarioId());
        var from = scenario.province(me.getLocationProvinceId()).map(p -> p.mainCity()).orElse(null);
        var to = scenario.province(war.getTargetProvinceId()).map(p -> p.mainCity()).orElse(null);
        if (from == null || to == null) {
            return worst;
        }
        double km = kilometres(from.lat(), from.lon(), to.lat(), to.lon());
        for (int i = 0; i < bands.size(); i++) {
            if (km <= bands.get(i)) {
                return penalties.get(i);
            }
        }
        return worst;
    }

    private static double kilometres(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2) + Math.cos(Math.toRadians(lat1))
                * Math.cos(Math.toRadians(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 6371 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    /** 9% de chance de perder 1% do exército principal (mínimo 1), sorteado pelo peso de cada tipo; a reserva repõe. */
    private Map<String, Long> casualties(String worldId, String accountId, Random random) {
        GameRulesFile.Military military = rules.military();
        if (random.nextInt(100) >= military.casualtyChancePercent()) {
            return Map.of();
        }
        List<ArmyUnit> army = units.findByWorldIdAndAccountId(worldId, accountId).stream()
                .filter(u -> u.getMain() > 0).sorted(Comparator.comparing(ArmyUnit::getUnit)).toList();
        long total = army.stream().mapToLong(ArmyUnit::getMain).sum();
        long dead = Math.min(total, Math.max(1, total * military.casualtyBp() / 10_000));
        Map<ArmyUnit, Long> left = new LinkedHashMap<>();
        army.forEach(u -> left.put(u, u.getMain()));
        Map<String, Long> losses = new LinkedHashMap<>();
        long remaining = total;
        for (long i = 0; i < dead; i++) {
            long pick = (long) (random.nextDouble() * remaining);
            for (Map.Entry<ArmyUnit, Long> entry : left.entrySet()) {
                if (pick < entry.getValue()) {
                    entry.setValue(entry.getValue() - 1);
                    losses.merge(entry.getKey().getUnit().name(), 1L, Long::sum);
                    break;
                }
                pick -= entry.getValue();
            }
            remaining--;
        }
        for (ArmyUnit unit : army) {
            long lost = losses.getOrDefault(unit.getUnit().name(), 0L);
            long refill = Math.min(lost, unit.getReserve());
            unit.add(-lost + refill, -refill);
        }
        return losses;
    }

    private OffsetDateTime freeAttackReadyAt(WorldPlayer me, OffsetDateTime now) {
        if (me.getFreeAttackAt() == null) {
            return null;
        }
        OffsetDateTime ready = me.getFreeAttackAt().plus(rules.gameMinutes(rules.military().freeAttackMinutes()));
        return now.isBefore(ready) ? ready : null;
    }

    // ---------------------------------------------------------------- revolta

    /**
     * Abre a revolta contra o governo do próprio país (Docs/01, seção 9.5):
     * felicidade abaixo de 50, uma revolta por vez, 3 dias de espera depois da
     * última e nunca no país de uma província só em paz. 5 minutos de
     * preparação e 24 horas de luta; a força de quem abre é o primeiro golpe
     * dos rebeldes.
     */
    @Transactional
    public WarsView startRevolt(Player player, UUID commandId, String worldId) {
        if (duplicate(player, commandId, WorldCommand.REVOLT_START, worldId, "")) {
            return view(player, worldId);
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldPlayer me = lockMe(worldId, player);
        settleDue(world, now);
        if (me.getCitizenshipCountryId() == null) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_CITIZEN, "Só cidadão abre revolta");
        }
        WorldCountry country = countries.findById(new WorldKey(worldId, me.getCitizenshipCountryId()))
                .orElseThrow();
        revoltProblem(worldId, country, now).ifPresent(problem -> {
            throw new WorldRuleException(WorldRuleException.Reason.REVOLT_NOT_ALLOWED, problem);
        });
        long raw = army.power(worldId, player.id());
        if (raw <= 0) {
            throw new WorldRuleException(WorldRuleException.Reason.NO_ARMY,
                    "Sem soldado no exército principal não há revolta");
        }
        GameRulesFile.Military military = rules.military();
        String capital = transfers.capitalOf(worldId, country);
        OffsetDateTime starts = now.plus(rules.gameMinutes(military.revoltPreparationMinutes()));
        War revolt = wars.save(new War(UUID.randomUUID().toString(), worldId, War.Kind.REVOLTA, country.getId(),
                country.getId(), capital, capital, now, starts, starts.plus(rules.gameMinutes(military.warHours() * 60L))));
        strike(revolt, me, War.Side.ATAQUE, raw, Payment.NONE, now);
        eventLog.record(worldId, WorldEvent.REVOLT_STARTED, player.id(), null, now, Map.of(
                "warId", revolt.getId(), "countryId", country.getId(), "happiness", happiness.of(country)));
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.REVOLT_START, worldId, "", now));
        return view(world, me, now);
    }

    /** Por que o país não pode ter revolta agora; vazio se pode. */
    private Optional<String> revoltProblem(String worldId, WorldCountry country, OffsetDateTime now) {
        GameRulesFile.Military military = rules.military();
        if (country.isExtinct() || country.isAwaitingFounding()) {
            return Optional.of("o país não tem governo para derrubar");
        }
        int mood = happiness.of(country);
        if (mood >= military.revoltBelow()) {
            return Optional.of("a felicidade do povo (" + mood + ") não está abaixo de " + military.revoltBelow());
        }
        Optional<War> last = wars.findFirstByWorldIdAndKindAndAttackerCountryIdOrderByDeclaredAtDesc(worldId,
                War.Kind.REVOLTA, country.getId());
        if (last.isPresent() && last.get().getClosedAt() == null) {
            return Optional.of("já há uma revolta no país");
        }
        if (last.isPresent() && now.isBefore(last.get().getClosedAt()
                .plus(rules.gameMinutes(military.revoltCooldownDays() * 24L * 60)))) {
            return Optional.of("a última revolta acabou há menos de " + military.revoltCooldownDays() + " dias");
        }
        long owned = provinces.findByWorldId(worldId).stream()
                .filter(p -> country.getId().equals(p.getCountryId())).count();
        if (owned == 1 && atPeace(country, now)) {
            return Optional.of("o país de uma província só está em paz depois da independência");
        }
        return Optional.empty();
    }

    /** Os rebeldes venceram: o que mais bateu, se não chefia outro país, assume. */
    private void revolutionWon(World world, War war, OffsetDateTime at) {
        String worldId = world.getId();
        WorldCountry country = countries.findById(new WorldKey(worldId, war.getAttackerCountryId())).orElseThrow();
        java.util.Set<String> otherHeads = countries.findByWorldId(worldId).stream()
                .filter(c -> !c.getId().equals(country.getId())).map(WorldCountry::getHeadAccountId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        String leader = participants.findByWarIdOrderByDamageDesc(war.getId()).stream()
                .filter(p -> p.getSide() == War.Side.ATAQUE).map(WarParticipant::getAccountId)
                .filter(id -> !otherHeads.contains(id)).findFirst().orElse(null);
        billResolver.revolutionWon(worldId, country, leader, at);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("warId", war.getId());
        data.put("countryId", country.getId());
        data.put("leader", leader);
        data.put("form", country.getGovernmentForm().name());
        eventLog.record(worldId, WorldEvent.REVOLT_WON, leader, null, at, data);
    }

    // ------------------------------------------------------------ cessar-fogo

    public enum CeasefireAction { PROPOR, ACEITAR, RECUSAR, RETIRAR }

    /**
     * Cessar-fogo (Docs/01, seção 9.4, página Ateşkes): só na guerra de
     * conquista em luta, pelo chefe de Estado ou pelo Ministro das Relações
     * Exteriores de um lado; o outro lado aceita ou recusa, e quem propôs
     * pode retirar. Uma proposta por vez. Aceito, a guerra acaba na hora sem
     * vencedor, a província fica e os automáticos dela desligam.
     */
    @Transactional
    public WarsView ceasefire(Player player, UUID commandId, String worldId, String warId, CeasefireAction action) {
        String argument = warId + ":" + action;
        if (duplicate(player, commandId, WorldCommand.CEASEFIRE, worldId, argument)) {
            return view(player, worldId);
        }
        World world = playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldPlayer me = lockMe(worldId, player);
        settleDue(world, now);
        War war = lockFightable(worldId, warId);
        if (war.getKind() != War.Kind.CONQUISTA) {
            throw new WorldRuleException(WorldRuleException.Reason.CEASEFIRE_NOT_ALLOWED,
                    "Cessar-fogo só na guerra de conquista entre dois Estados");
        }
        if (!war.isActiveAt(now)) {
            throw new WorldRuleException(WorldRuleException.Reason.CEASEFIRE_NOT_ALLOWED,
                    war.getClosedAt() != null ? "A guerra acabou" : "Na preparação não há cessar-fogo");
        }
        String mine = negotiatorFor(war, player.id()).orElseThrow(() -> new WorldRuleException(
                WorldRuleException.Reason.NOT_A_NEGOTIATOR,
                "Cessar-fogo é do chefe de Estado ou do Ministro das Relações Exteriores de um dos lados"));
        String pending = pendingCeasefire(war);
        switch (action) {
            case PROPOR -> {
                if (pending != null) {
                    throw new WorldRuleException(WorldRuleException.Reason.CEASEFIRE_NOT_ALLOWED,
                            "Já há uma proposta de cessar-fogo nesta guerra");
                }
                war.proposeCeasefire(mine, player.id(), now);
                eventLog.record(worldId, WorldEvent.CEASEFIRE_PROPOSED, player.id(), commandId, now,
                        Map.of("warId", warId, "countryId", mine));
            }
            case RETIRAR -> {
                if (!mine.equals(pending)) {
                    throw new WorldRuleException(WorldRuleException.Reason.CEASEFIRE_NOT_ALLOWED,
                            "Não há proposta do seu país para retirar");
                }
                war.clearCeasefire();
            }
            case RECUSAR, ACEITAR -> {
                if (pending == null || mine.equals(pending)) {
                    throw new WorldRuleException(WorldRuleException.Reason.CEASEFIRE_NOT_ALLOWED,
                            "Não há proposta do outro lado para responder");
                }
                war.clearCeasefire();
                if (action == CeasefireAction.ACEITAR) {
                    war.close(War.Result.CESSAR_FOGO, now);
                    for (WorldPlayer fighter : players.findByWorldIdAndAutoWarIdOrderByAccountId(worldId, warId)) {
                        players.findByIdForUpdate(worldId, fighter.getAccountId()).ifPresent(WorldPlayer::stopAuto);
                    }
                    Map<String, Object> data = new LinkedHashMap<>();
                    data.put("warId", warId);
                    data.put("proposedBy", pending);
                    data.put("acceptedBy", mine);
                    eventLog.record(worldId, WorldEvent.CEASEFIRE_SIGNED, player.id(), commandId, now, data);
                }
            }
            default -> throw new IllegalStateException();
        }
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.CEASEFIRE, worldId, argument, now));
        return view(world, me, now);
    }

    /** Os países da guerra agora: os donos atuais das duas províncias (a guerra segue a troca de dono). */
    private List<String> partiesOf(War war) {
        String attacker = provinces.findById(new WorldKey(war.getWorldId(), war.getAttackerProvinceId()))
                .map(WorldProvince::getCountryId).orElse(war.getAttackerCountryId());
        String defender = provinces.findById(new WorldKey(war.getWorldId(), war.getTargetProvinceId()))
                .map(WorldProvince::getCountryId).orElse(war.getDefenderCountryId());
        return List.of(attacker, defender);
    }

    /** O país que o jogador representa na guerra: chefe de Estado ou Relações Exteriores de um dos lados. */
    private Optional<String> negotiatorFor(War war, String accountId) {
        if (war.getKind() != War.Kind.CONQUISTA) {
            return Optional.empty();
        }
        return partiesOf(war).stream().distinct()
                .filter(country -> offices.headOr(war.getWorldId(), country, accountId, CabinetRole.RELACOES_EXTERIORES))
                .findFirst();
    }

    /** A proposta pendente, se quem propôs ainda é parte da guerra; a de quem deixou de ser cai. */
    private String pendingCeasefire(War war) {
        String by = war.getCeasefireCountryId();
        if (by != null && !partiesOf(war).contains(by)) {
            war.clearCeasefire();
            return null;
        }
        return by;
    }

    // -------------------------------------------------------------- resultado

    /** Fecha as guerras vencidas, na ordem do fim. */
    @Transactional
    public void settleDue(World world, OffsetDateTime now) {
        for (War due : wars.findByWorldIdAndClosedAtIsNullOrderByEndsAt(world.getId())) {
            if (now.isBefore(due.getEndsAt())) {
                break;
            }
            // Os golpes automáticos que venceram antes do fim contam: dá-se primeiro, na ordem jogador → guerra.
            for (WorldPlayer fighter : players.findByWorldIdAndAutoWarIdOrderByAccountId(world.getId(), due.getId())) {
                players.findByIdForUpdate(world.getId(), fighter.getAccountId())
                        .ifPresent(locked -> catchUp(locked, due.getEndsAt()));
            }
            War war = wars.findByIdForUpdate(due.getId()).orElseThrow();
            if (war.getClosedAt() == null) {
                resolve(world, war);
            }
        }
    }

    private void resolve(World world, War war) {
        String worldId = world.getId();
        OffsetDateTime at = war.getEndsAt();
        if (war.getKind() == War.Kind.EVENTO) {
            resolveEvent(war, at);
            return;
        }
        WorldProvince target = provinces.findByIdForUpdate(worldId, war.getTargetProvinceId()).orElseThrow();
        // Se as províncias trocaram de dono, a guerra segue com os donos de agora.
        String attacker = provinces.findById(new WorldKey(worldId, war.getAttackerProvinceId()))
                .map(WorldProvince::getCountryId).orElse(war.getAttackerCountryId());
        String defender = target.getCountryId();
        War.Result result;
        if (war.getKind() == War.Kind.OPERACAO
                || (war.getKind() == War.Kind.CONQUISTA && attacker.equals(defender))) {
            result = War.Result.SEM_EFEITO;
        } else if (war.getAttackDamage() > war.getDefenseDamage()) {
            result = War.Result.ATAQUE;
        } else if (war.getAttackDamage() == war.getDefenseDamage()) {
            result = War.Result.EMPATE;
        } else {
            result = War.Result.DEFESA;
        }
        war.close(result, at);
        if (war.getKind() == War.Kind.OPERACAO) {
            return;
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("warId", war.getId());
        data.put("result", result.name());
        data.put("attackDamage", war.getAttackDamage());
        data.put("defenseDamage", war.getDefenseDamage());
        eventLog.record(worldId, WorldEvent.WAR_ENDED, null, null, at, data);
        if (result == War.Result.ATAQUE && war.getKind() == War.Kind.REVOLTA) {
            revolutionWon(world, war, at);
        } else if (result == War.Result.ATAQUE && war.getKind() == War.Kind.INDEPENDENCIA) {
            independenceWar.won(world, war, at);
        } else if (result == War.Result.ATAQUE) {
            conquer(world, war, target, attacker, defender, at);
        }
    }

    /** Fim da guerra de evento: vence o lado de mais dano; o prêmio vai ao lado vencedor. */
    private void resolveEvent(War war, OffsetDateTime at) {
        War.Result result = war.getAttackDamage() > war.getDefenseDamage() ? War.Result.ATAQUE
                : war.getAttackDamage() < war.getDefenseDamage() ? War.Result.DEFESA : War.Result.EMPATE;
        war.close(result, at);
        eventWars.payPrize(war, at);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("warId", war.getId());
        data.put("kind", war.getKind().name());
        data.put("result", result.name());
        data.put("attackDamage", war.getAttackDamage());
        data.put("defenseDamage", war.getDefenseDamage());
        eventLog.record(war.getWorldId(), WorldEvent.WAR_ENDED, null, null, at, data);
    }

    /**
     * A província passa ao atacante (Docs/01, seção 9.3): metade dos prédios,
     * para baixo, cai ao acaso; 30% do valor dos prédios vira saque no tesouro
     * da província atacante; o governador sai. Caída a capital, a província
     * restante com maior tesouro vira capital; sem província, o país acaba.
     */
    private void conquer(World world, War war, WorldProvince target, String attacker, String defender,
            OffsetDateTime at) {
        String worldId = world.getId();
        WorldCountry loser = countries.findById(new WorldKey(worldId, defender)).orElseThrow();
        boolean capitalFell = target.getId().equals(transfers.capitalOf(worldId, loser));
        GameRulesFile.Buildings buildings = rules.buildings();
        int lootPercent = rules.military().lootPercent();
        long lootMoney = 0;
        Map<Resource, Long> lootResources = new EnumMap<>(Resource.class);
        int standing = 0;
        for (BuildingType type : BuildingType.values()) {
            int count = target.buildings(type);
            standing += count;
            GameRulesFile.BuildingRule rule = buildings.types().get(type);
            lootMoney += value(rule.money(), count) * lootPercent / 100;
            for (Map.Entry<Resource, Integer> cost : rule.resources().entrySet()) {
                lootResources.merge(cost.getKey(), value(cost.getValue(), count) * lootPercent / 100, Long::sum);
            }
        }
        Random random = new Random(war.getId().hashCode());
        Map<String, Integer> destroyed = new LinkedHashMap<>();
        for (int i = 0; i < standing / 2; i++) {
            int left = 0;
            for (BuildingType type : BuildingType.values()) {
                left += target.buildings(type);
            }
            int pick = random.nextInt(left);
            for (BuildingType type : BuildingType.values()) {
                if (pick < target.buildings(type)) {
                    target.addBuildings(type, -1);
                    destroyed.merge(type.name(), 1, Integer::sum);
                    break;
                }
                pick -= target.buildings(type);
            }
        }
        long loot = lootMoney;
        provinces.findByIdForUpdate(worldId, war.getAttackerProvinceId())
                .ifPresent(base -> base.changeTreasury(loot, lootResources));
        target.transferTo(attacker);
        governors.findById(new ProvinceGovernor.Key(worldId, target.getId())).ifPresent(governor -> {
            governors.delete(governor);
            governors.flush();
        });
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("warId", war.getId());
        data.put("provinceId", target.getId());
        data.put("from", defender);
        data.put("to", attacker);
        data.put("destroyed", destroyed);
        data.put("lootMoney", lootMoney);
        eventLog.record(worldId, WorldEvent.PROVINCE_CONQUERED, null, null, at, data);

        List<WorldProvince> remaining = provinces.findByWorldId(worldId).stream()
                .filter(p -> defender.equals(p.getCountryId())).toList();
        if (remaining.isEmpty()) {
            extinguish(worldId, loser, attacker, war, at);
        } else if (capitalFell) {
            remaining.stream().max(Comparator.comparingLong(WorldProvince::treasuryMoney)
                    .thenComparing(WorldProvince::getId, Comparator.reverseOrder()))
                    .ifPresent(p -> loser.moveCapital(p.getId()));
        }
    }

    /** O país perdeu a última província: os cidadãos passam ao vencedor e as outras guerras dele acabam. */
    void extinguish(String worldId, WorldCountry loser, String winner, War war, OffsetDateTime at) {
        loser.extinguish(at);
        embargoes.deleteByWorldIdAndCountryId(worldId, loser.getId());
        embargoes.deleteByWorldIdAndTargetCountryId(worldId, loser.getId());
        cabinet.deleteAll(cabinet.findByWorldIdAndCountryId(worldId, loser.getId()));
        cabinet.flush();
        int citizens = 0;
        for (WorldPlayer citizen : players.findByWorldIdAndCitizenshipCountryId(worldId, loser.getId())) {
            citizen.changeCitizenship(winner);
            citizens++;
        }
        for (War other : wars.findByWorldIdAndClosedAtIsNullOrderByEndsAt(worldId)) {
            if (!other.getId().equals(war.getId()) && other.sideOf(loser.getId()) != null) {
                other.close(War.Result.SEM_EFEITO, at);
            }
        }
        eventLog.record(worldId, WorldEvent.COUNTRY_EXTINCT, null, null, at, Map.of(
                "countryId", loser.getId(), "winner", winner, "citizens", citizens));
    }

    private long value(long base, int count) {
        GameRulesFile.Buildings b = rules.buildings();
        return BuildingMath.total(base, 0, count, b.priceStepPercent(), b.priceStepEvery());
    }

    private boolean atPeace(WorldCountry country, OffsetDateTime now) {
        return country.getIndependentSince() != null && now.isBefore(country.getIndependentSince()
                .plus(rules.gameMinutes(rules.military().peaceDaysAfterIndependence() * 24L * 60)));
    }

    private ProvinceGraph graph(World world) {
        return scenarios.get(world.getScenarioId()).graph();
    }

    private PlayerView.Place place(String worldId, String provinceId) {
        return new PlayerView.Place(provinceId, transfers.provinceNameOf(worldId, provinceId));
    }
}
