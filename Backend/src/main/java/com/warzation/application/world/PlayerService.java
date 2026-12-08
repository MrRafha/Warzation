package com.warzation.application.world;

import com.warzation.application.CommandConflictException;
import com.warzation.application.InvalidCommandException;
import com.warzation.application.ResourceNotFoundException;
import com.warzation.application.map.LoadedScenario;
import com.warzation.application.map.NoRouteException;
import com.warzation.application.map.ScenarioCatalog;
import com.warzation.application.map.ScenarioFile;
import com.warzation.application.player.Player;
import com.warzation.application.rules.GameRules;
import com.warzation.application.rules.GameRulesFile;
import com.warzation.domain.economy.FactoryRepository;
import com.warzation.domain.economy.Production;
import com.warzation.domain.economy.Resource;
import com.warzation.domain.province.BuildingType;
import com.warzation.domain.skill.Passive;
import com.warzation.domain.skill.PlayerClass;
import com.warzation.domain.skill.Skill;
import com.warzation.domain.skill.SkillMath;
import com.warzation.domain.world.Energy;
import com.warzation.domain.world.Progression;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldCommand;
import com.warzation.domain.world.WorldCommandRepository;
import com.warzation.domain.world.WorldCountry;
import com.warzation.domain.world.WorldCountryRepository;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import com.warzation.domain.world.WorldRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ações e leitura do próprio jogador dentro de um mundo: HP, pílulas, nível e
 * viagem (Docs/01, seções 4 e 11). O jogador é bloqueado em cada ação, então
 * cliques duplos com commandIds diferentes também não gastam duas vezes.
 */
@Service
public class PlayerService {

    private final WorldRepository worlds;
    private final WorldCountryRepository countries;
    private final WorldPlayerRepository players;
    private final WorldCommandRepository commands;
    private final WorldEventLog eventLog;
    private final ScenarioCatalog scenarios;
    private final GameRules rules;
    private final FactoryRepository factories;
    private final IndexService indices;
    private final PartyPerks partyPerks;
    private final Clock clock;
    private final Badges badges;
    private final WarService wars;
    private final Borders borders;
    private final MetricsService metrics;

    public PlayerService(
            WorldRepository worlds,
            WorldCountryRepository countries,
            WorldPlayerRepository players,
            WorldCommandRepository commands,
            WorldEventLog eventLog,
            ScenarioCatalog scenarios,
            GameRules rules,
            FactoryRepository factories,
            IndexService indices,
            PartyPerks partyPerks,
            Clock clock,
            Badges badges,
            Borders borders,
            MetricsService metrics,
            @org.springframework.context.annotation.Lazy WarService wars) {
        this.metrics = metrics;
        this.wars = wars;
        this.borders = borders;
        this.worlds = worlds;
        this.countries = countries;
        this.players = players;
        this.commands = commands;
        this.eventLog = eventLog;
        this.scenarios = scenarios;
        this.rules = rules;
        this.factories = factories;
        this.indices = indices;
        this.partyPerks = partyPerks;
        this.clock = clock;
        this.badges = badges;
    }

    /**
     * Estado do próprio jogador; só para quem está ativo no mundo. Abrir o
     * jogo conta como ter entrado naquele dia (membro de elite do partido).
     */
    @Transactional
    public PlayerView me(Player player, String worldId) {
        World world = require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        // A marca trava a linha do jogador: o dia ativo (métricas do admin) só grava uma vez.
        if (players.touch(worldId, player.id(), now, now.minus(rules.gameMinutes(1))) > 0) {
            metrics.markActive(worldId, player.id(), now);
        }
        WorldPlayer me = players.findById(new WorldPlayerKey(worldId, player.id()))
                .filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
        return view(world, player, me, now);
    }

    /** Usa pílulas: 1 pílula = 1 HP, até completar o HP, com espera entre usos. */
    @Transactional
    public PlayerCommandResult usePills(Player player, UUID commandId, String worldId, int amount) {
        String argument = Integer.toString(amount);
        Optional<PlayerCommandResult> duplicate = duplicate(player, commandId, WorldCommand.USE_PILLS, worldId, argument);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = require(worldId);
        WorldPlayer me = lockActive(player, worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        settle(me, now);

        int maxHp = rules.world().maxHp();
        if (amount < 1) {
            throw new InvalidCommandException("Comando inválido", Map.of("amount", "precisa ser ao menos 1"));
        }
        if (me.getHp() >= maxHp) {
            throw new WorldRuleException(WorldRuleException.Reason.HP_FULL, "Seu HP já está cheio");
        }
        if (amount > maxHp - me.getHp()) {
            throw new InvalidCommandException("Comando inválido",
                    Map.of("amount", "no máximo " + (maxHp - me.getHp()) + " (o que falta para o HP cheio)"));
        }
        if (amount > me.getPills()) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_ENOUGH_PILLS,
                    "Você tem " + me.getPills() + " pílula(s)");
        }
        OffsetDateTime readyAt = pillReadyAt(me);
        if (readyAt != null && now.isBefore(readyAt)) {
            throw new WorldRuleException(WorldRuleException.Reason.PILL_COOLDOWN,
                    "Aguarde até " + readyAt + " para usar pílulas de novo");
        }

        me.usePills(amount, maxHp, now);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.USE_PILLS, worldId, argument, now));
        eventLog.record(worldId, WorldEvent.PILLS_USED, player.id(), commandId, now, Map.of("amount", amount));
        return new PlayerCommandResult(commandId, WorldCommandResult.Status.APPLIED, view(world, player, me, now));
    }

    /** Quanto custa e quanto demora ir de onde o jogador está até {@code provinceId}. */
    @Transactional(readOnly = true)
    public TravelQuote quote(Player player, String worldId, String provinceId) {
        World world = require(worldId);
        WorldPlayer me = players.findById(new WorldPlayerKey(worldId, player.id()))
                .filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
        OffsetDateTime now = OffsetDateTime.now(clock);
        return quote(world, me, me.locationAt(now), provinceId);
    }

    /**
     * Viaja pela menor rota terrestre até {@code provinceId}. O custo é pago na
     * partida; a localização muda só na chegada, e até lá não dá para começar
     * outra viagem.
     */
    @Transactional
    public PlayerCommandResult travel(Player player, UUID commandId, String worldId, String provinceId) {
        Optional<PlayerCommandResult> duplicate = duplicate(player, commandId, WorldCommand.TRAVEL, worldId, provinceId);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = require(worldId);
        WorldPlayer me = lockActive(player, worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        settle(me, now);

        if (me.isTravelingAt(now)) {
            throw new WorldRuleException(WorldRuleException.Reason.ALREADY_TRAVELING,
                    "Você já está viajando; chega em " + me.getTravelArrivesAt());
        }
        String from = me.getLocationProvinceId();
        if (from.equals(provinceId)) {
            throw new WorldRuleException(WorldRuleException.Reason.ALREADY_THERE, "Você já está nesta província");
        }
        TravelQuote quote = quote(world, me, from, provinceId);
        if (!quote.visasNeeded().isEmpty()) {
            throw new WorldRuleException(WorldRuleException.Reason.VISA_REQUIRED,
                    "A rota entra em país de fronteiras fechadas sem visto: " + quote.visasNeeded().stream()
                            .map(PlayerView.Place::name).collect(java.util.stream.Collectors.joining(", ")));
        }
        if (!quote.affordable()) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_ENOUGH_MONEY,
                    "A viagem custa R$ " + quote.cost() + " e você tem R$ " + me.getMoney());
        }

        OffsetDateTime arrivesAt = now.plusSeconds(quote.seconds());
        me.startTravel(provinceId, arrivesAt, quote.cost());
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.TRAVEL, worldId, provinceId, now));
        eventLog.record(worldId, WorldEvent.PLAYER_TRAVELED, player.id(), commandId, now, Map.of(
                "from", from, "to", provinceId, "hops", quote.hops(), "cost", quote.cost(),
                "arrivesAt", arrivesAt.toString()));
        return new PlayerCommandResult(commandId, WorldCommandResult.Status.APPLIED, view(world, player, me, now));
    }

    private TravelQuote quote(World world, WorldPlayer me, String from, String to) {
        long money = me.getMoney();
        LoadedScenario scenario = scenarios.get(world.getScenarioId());
        if (scenario.province(to).isEmpty()) {
            throw new ResourceNotFoundException("Província não encontrada: " + to);
        }
        List<String> route = scenario.graph().route(from, to).orElseThrow(() -> new NoRouteException(from, to));
        int hops = route.size() - 1;
        GameRulesFile.Travel travel = rules.travel();
        long cost = (long) travel.costPerHop() * hops;
        // Voo Rápido reduz o tempo de viagem (Docs/01, seção 6.2).
        long fastFlightBp = (long) me.passive(Passive.VOO_RAPIDO) * rules.skills().vooRapidoBpPerPoint();
        // A Agência de viagens do partido reduz por cima do Voo Rápido.
        long agencyBp = partyPerks.travelBp(me, OffsetDateTime.now(clock));
        Duration duration = rules.gameMinutes((long) travel.minutesPerHop() * hops)
                .multipliedBy(10_000 - fastFlightBp).dividedBy(10_000)
                .multipliedBy(10_000 - agencyBp).dividedBy(10_000);
        return new TravelQuote(place(scenario, from), place(scenario, to),
                route.stream().map(id -> place(scenario, id)).toList(), hops, cost,
                Math.max(1, duration.toSeconds()), money >= cost,
                borders.visasNeeded(world.getId(), me, route).stream()
                        .map(c -> new PlayerView.Place(c.getId(), c.getName())).toList());
    }

    /** Nível de Cientista no instante pedido (conta o upgrade que já terminou). */
    int scientistOf(WorldPlayer me, OffsetDateTime now) {
        return me.skillAt(Skill.CIENTISTA, now);
    }

    /** Capacidade do armazém para cada recurso (página Pazar). */
    long warehouseCapacity(WorldPlayer me, OffsetDateTime now) {
        GameRulesFile.Economy economy = rules.economy();
        long base = economy.warehouseBaseCapacity() + (long) economy.warehousePerPlayerLevel() * me.getLevel();
        return Production.warehouseCapacity(base, scientistOf(me, now),
                economy.scientistWarehouseBp(), me.passive(Passive.ARMAZEM_GRANDE),
                rules.skills().armazemGrandeBpPerPoint());
    }

    /** Quanto ainda cabe de um recurso no armazém. */
    long warehouseRoom(WorldPlayer me, Resource resource, OffsetDateTime now) {
        return Math.max(0, warehouseCapacity(me, now) - me.stock(resource));
    }

    /** Custo para subir a habilidade ao nível {@code level}. */
    long upgradeCost(int level) {
        return SkillMath.cost(rules.skills().costPerLevel(), level);
    }

    /**
     * Tempo real para subir ao nível {@code level}. A carreira acadêmica reduz
     * o tempo pelo índice de Educação da província da carreira, esteja o
     * jogador onde estiver.
     */
    Duration upgradeDuration(WorldPlayer me, int level) {
        GameRulesFile.Skills skills = rules.skills();
        long seconds = SkillMath.seconds(skills.timeBaseSeconds(), skills.timeExponentPermille(), level);
        long academicBp = academicReductionBp(me);
        // Acadêmico (classe): −10% depois dos outros redutores (Sınıf Sistemi).
        long reduced = SkillMath.reduced(seconds, academicBp);
        if (me.hasClass(PlayerClass.ACADEMICO)) {
            reduced = SkillMath.reduced(reduced, rules.classes().academicTimeBp());
        }
        Duration real = rules.gameSeconds(reduced);
        return real.isZero() ? Duration.ofSeconds(1) : real;
    }

    long academicReductionBp(WorldPlayer me) {
        return me.getAcademicProvinceId() == null ? 0
                : indices.educationReductionBp(indices.of(me.getWorldId(), me.getAcademicProvinceId(),
                        BuildingType.ESCOLA));
    }

    /**
     * HP por intervalo, pelo índice de Saúde da província onde o jogador está.
     * O valor vale para todo o tempo desde a última gravação; cada ação grava,
     * então a diferença só aparece se o índice mudar sem o jogador agir.
     */
    int regenPerTick(WorldPlayer me, OffsetDateTime now) {
        return indices.healthRegen(indices.of(me.getWorldId(), me.locationAt(now), BuildingType.HOSPITAL));
    }

    private PlayerView.Skills skillsView(LoadedScenario scenario, WorldPlayer me, OffsetDateTime now) {
        GameRulesFile.Skills skills = rules.skills();
        java.util.List<PlayerView.SkillLevel> levels = new java.util.ArrayList<>();
        for (Skill skill : Skill.values()) {
            int level = me.skillAt(skill, now);
            boolean max = level >= skills.maxLevel();
            levels.add(new PlayerView.SkillLevel(skill.name(), level,
                    max ? null : upgradeCost(level + 1),
                    max ? null : upgradeDuration(me, level + 1).toSeconds()));
        }
        PlayerView.Upgrade upgrade = me.isUpgradingAt(now)
                ? new PlayerView.Upgrade(me.getUpgradeSkill().name(), me.skill(me.getUpgradeSkill()) + 1,
                        me.getUpgradeEndsAt())
                : null;
        Map<String, Integer> values = new java.util.LinkedHashMap<>();
        Map<String, Integer> maxima = new java.util.LinkedHashMap<>();
        int used = 0;
        for (Passive passive : Passive.values()) {
            values.put(passive.name(), me.passive(passive));
            maxima.put(passive.name(), skills.passiveMax().get(passive));
            used += me.passive(passive);
        }
        PlayerView.Academic academic = me.getAcademicProvinceId() == null ? null
                : new PlayerView.Academic(place(scenario, me.getAcademicProvinceId()),
                        indices.of(me.getWorldId(), me.getAcademicProvinceId(), BuildingType.ESCOLA).label(),
                        academicReductionBp(me));
        return new PlayerView.Skills(levels, upgrade,
                new PlayerView.Passives(me.getLevel(), used, values, maxima), academic, classView(me, now));
    }

    private PlayerView.PlayerClassView classView(WorldPlayer me, OffsetDateTime now) {
        OffsetDateTime unlocksAt = classUnlocksAt(me);
        boolean locked = unlocksAt != null && now.isBefore(unlocksAt);
        java.util.List<String> available = locked ? java.util.List.of()
                : java.util.Arrays.stream(PlayerClass.values())
                        .filter(c -> c != me.getPlayerClass())
                        .filter(c -> me.getPlayerClass() != null || !c.isUnlockedAfterFirst())
                        .map(Enum::name).toList();
        return new PlayerView.PlayerClassView(me.getPlayerClass() == null ? null : me.getPlayerClass().name(),
                me.getClassChosenAt(), locked ? unlocksAt : null, available);
    }

    /** Quando a troca de classe destrava; nulo para quem ainda não escolheu. */
    OffsetDateTime classUnlocksAt(WorldPlayer me) {
        return me.getClassChosenAt() == null ? null
                : me.getClassChosenAt().plusDays(rules.classes().changeLockDays());
    }

    /** XP de um turno de trabalho, com o bônus do Suprimento e Instrução e o da Sede de formação. */
    int workXp(WorldPlayer me, int factoryLevel, OffsetDateTime now) {
        GameRulesFile.Economy economy = rules.economy();
        int base = Production.baseWorkXp(economy.workXpBase(), economy.workXpPerFactoryLevel(), factoryLevel,
                economy.workXpPercent());
        return Production.workXp(base, me.skillAt(Skill.SUPRIMENTO, now),
                rules.skills().suprimentoXpBp(), partyPerks.xpBp(me, now));
    }

    /** Aplica o tempo até agora, com os golpes automáticos que venceram no caminho. */
    void settle(WorldPlayer me, OffsetDateTime now) {
        wars.catchUp(me, now);
        settleAt(me, now);
    }

    /** Só o tempo (HP, viagem, habilidade), sem os golpes automáticos. */
    void settleAt(WorldPlayer me, OffsetDateTime at) {
        me.settle(at, rules.world().maxHp(), regenPerTick(me, at), tick());
    }

    private Duration tick() {
        return rules.gameMinutes(rules.player().hpTickMinutes());
    }

    private OffsetDateTime pillReadyAt(WorldPlayer me) {
        return me.getPillUsedAt() == null ? null
                : me.getPillUsedAt().plus(rules.gameMinutes(rules.player().pillCooldownMinutes()));
    }

    PlayerView view(World world, Player player, WorldPlayer me, OffsetDateTime now) {
        LoadedScenario scenario = scenarios.get(world.getScenarioId());
        GameRulesFile.Player p = rules.player();
        int maxHp = rules.world().maxHp();
        Duration tick = tick();
        int perTick = regenPerTick(me, now);
        Energy.State energy = me.energyAt(now, maxHp, perTick, tick);
        boolean full = energy.hp() >= maxHp;
        Map<String, String> countryNames = countries.findByWorldId(world.getId()).stream()
                .collect(Collectors.toMap(WorldCountry::getId, WorldCountry::getName));
        OffsetDateTime readyAt = pillReadyAt(me);
        PlayerView.Travel travel = me.isTravelingAt(now)
                ? new PlayerView.Travel(place(scenario, me.getTravelToProvinceId()), me.getTravelArrivesAt())
                : null;
        return new PlayerView(
                world.getId(),
                me.getAccountId(),
                player.name(),
                me.getLevel(),
                me.getXp(),
                rules.progression().xpToNext(me.getLevel()),
                energy.hp(),
                maxHp,
                new PlayerView.Regen(perTick, Math.max(1, tick.toSeconds()),
                        full ? null : energy.since().plus(tick),
                        Energy.fullAt(energy, maxHp, perTick, tick)),
                me.getMoney(),
                me.getDiamonds(),
                me.getPills(),
                readyAt != null && readyAt.isAfter(now) ? readyAt : null,
                new PlayerView.Place(me.getCitizenshipCountryId(), countryNames.get(me.getCitizenshipCountryId())),
                place(scenario, me.locationAt(now)),
                travel,
                me.getJobFactoryId() == null ? null : factories.findById(me.getJobFactoryId())
                        .map(f -> new PlayerView.Job(f.getId(), f.getType().name(), place(scenario, f.getProvinceId())))
                        .orElse(null),
                new PlayerView.Warehouse(me.stock(Resource.COURO), me.stock(Resource.TRM),
                        me.stock(Resource.PETROLEO), me.stock(Resource.OURO), me.stockTotal(), warehouseCapacity(me, now)),
                skillsView(scenario, me, now),
                me.getPartyId() == null ? null : new PlayerView.Party(me.getPartyId(), me.getPartyRole()),
                me.getPartyRequestId(),
                me.getJoinedAt(),
                me.getReputation(),
                new PlayerView.Honors(badges.of(world.getId(), me.getAccountId()),
                        badges.warWins(world.getId(), me.getAccountId())));
    }

    static PlayerView.Place place(LoadedScenario scenario, String provinceId) {
        return new PlayerView.Place(provinceId,
                scenario.province(provinceId).map(ScenarioFile.Province::name).orElse(provinceId));
    }

    private Optional<PlayerCommandResult> duplicate(Player player, UUID commandId, String type, String worldId,
            String argument) {
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isEmpty()) {
            return Optional.empty();
        }
        if (!previous.get().sameAction(player.id(), type, worldId, argument)) {
            throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
        }
        World world = require(worldId);
        WorldPlayer me = players.findById(new WorldPlayerKey(worldId, player.id())).orElseThrow();
        return Optional.of(new PlayerCommandResult(commandId, WorldCommandResult.Status.DUPLICATE,
                view(world, player, me, OffsetDateTime.now(clock))));
    }

    private WorldPlayer lockActive(Player player, String worldId) {
        return players.findByIdForUpdate(worldId, player.id())
                .filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
    }

    /** Nome da província no cenário do mundo; o próprio id se o cenário não a tiver. */
    String provinceName(World world, String provinceId) {
        return place(scenarios.get(world.getScenarioId()), provinceId).name();
    }

    World require(String worldId) {
        return worlds.findById(worldId)
                .orElseThrow(() -> new ResourceNotFoundException("Mundo não encontrado: " + worldId));
    }

    static WorldRuleException notInWorld() {
        return new WorldRuleException(WorldRuleException.Reason.NOT_IN_WORLD, "Você não está neste mundo");
    }
}
