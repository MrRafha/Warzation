package com.warzation.application.world;

import com.warzation.domain.world.MoneyMove;
import com.warzation.application.CommandConflictException;
import com.warzation.application.InvalidCommandException;
import com.warzation.application.ResourceNotFoundException;
import com.warzation.application.map.LoadedScenario;
import com.warzation.application.map.ScenarioCatalog;
import com.warzation.application.player.Player;
import com.warzation.application.rules.GameRules;
import com.warzation.application.rules.GameRulesFile;
import com.warzation.domain.economy.Factory;
import com.warzation.domain.economy.FactoryRepository;
import com.warzation.domain.economy.FactoryIcon;
import com.warzation.domain.economy.FactoryIconRepository;
import com.warzation.domain.economy.FactoryType;
import com.warzation.domain.economy.Production;
import com.warzation.domain.economy.Resource;
import com.warzation.domain.economy.WageMode;
import com.warzation.domain.province.BuildingType;
import com.warzation.domain.skill.PlayerClass;
import com.warzation.domain.world.Account;
import com.warzation.domain.world.AccountRepository;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldCommand;
import com.warzation.domain.world.WorldCommandRepository;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import com.warzation.domain.world.WorldProvince;
import com.warzation.domain.world.WorldProvinceRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fábricas, emprego e o turno de trabalho (Docs/01, seção 5).
 *
 * <p>Ordem de bloqueio, igual em toda ação, para não haver impasse entre
 * transações: primeiro os jogadores (por id da conta), depois a fábrica,
 * depois a província.
 */
@Service
public class FactoryService {

    private static final String MONEY = "MONEY";

    @org.springframework.beans.factory.annotation.Autowired
    private XpLog xpLog;

    private final FactoryRepository factories;
    private final WorldPlayerRepository players;
    private final WorldProvinceRepository provinces;
    private final WorldCommandRepository commands;
    private final AccountRepository accounts;
    private final WorldEventLog eventLog;
    private final ScenarioCatalog scenarios;
    private final PlayerService playerService;
    private final GameRules rules;
    private final IndexService indices;
    private final Clock clock;
    private final Badges badges;
    private final com.warzation.domain.world.WorldCountryRepository countries;

    /** Ícones das fábricas (pedido de 09/12/2026), fora do construtor antigo. */
    @org.springframework.beans.factory.annotation.Autowired
    private FactoryIconRepository icons;

    /** Ícone servido em GET /api/v1/factory-icons/{factoryId}. */
    public record Icon(String contentType, byte[] data, OffsetDateTime updatedAt) {
    }

    public FactoryService(
            FactoryRepository factories,
            WorldPlayerRepository players,
            WorldProvinceRepository provinces,
            WorldCommandRepository commands,
            AccountRepository accounts,
            WorldEventLog eventLog,
            ScenarioCatalog scenarios,
            PlayerService playerService,
            GameRules rules,
            IndexService indices,
            Clock clock,
            Badges badges,
            com.warzation.domain.world.WorldCountryRepository countries) {
        this.countries = countries;
        this.factories = factories;
        this.players = players;
        this.provinces = provinces;
        this.commands = commands;
        this.accounts = accounts;
        this.eventLog = eventLog;
        this.scenarios = scenarios;
        this.playerService = playerService;
        this.rules = rules;
        this.indices = indices;
        this.clock = clock;
        this.badges = badges;
    }

    // ---------------------------------------------------------------- leituras

    @Transactional(readOnly = true)
    public List<FactoryView> inProvince(String worldId, String provinceId) {
        World world = playerService.require(worldId);
        if (provinces.findById(new com.warzation.domain.world.WorldKey(worldId, provinceId)).isEmpty()) {
            throw new ResourceNotFoundException("Província não encontrada: " + provinceId);
        }
        // A fábrica do Estado vem primeiro: é onde o jogador novo começa.
        return factories.findByWorldIdAndProvinceIdOrderByCreatedAt(worldId, provinceId).stream()
                .sorted(java.util.Comparator.comparing((Factory f) -> !f.isState()))
                .map(f -> view(world, f))
                .toList();
    }

    @Transactional(readOnly = true)
    public FactoryView get(String worldId, String factoryId) {
        World world = playerService.require(worldId);
        return view(world, requireFactory(worldId, factoryId));
    }

    @Transactional(readOnly = true)
    public List<FactoryView> mine(Player player, String worldId) {
        World world = playerService.require(worldId);
        requireActive(player, worldId);
        return factories.findByWorldIdAndOwnerAccountIdOrderByCreatedAt(worldId, player.id()).stream()
                .map(f -> view(world, f))
                .toList();
    }

    // ------------------------------------------------------------------ ações

    /**
     * Abre uma fábrica na província onde o jogador está, pagando o custo de
     * construção. O dono define o salário já na abertura. O id da fábrica é o
     * próprio commandId, para que o reenvio devolva a mesma fábrica.
     */
    @Transactional
    public FactoryCommandResult build(Player player, UUID commandId, String worldId, FactoryType type,
            WageMode wageMode, long wageValue, String rawName) {
        String name = cleanName(rawName);
        String argument = type + ":" + wageMode + ":" + wageValue + ":" + name;
        Optional<FactoryCommandResult> duplicate = duplicate(player, commandId, WorldCommand.BUILD_FACTORY, worldId,
                argument, commandId.toString());
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        validateWage(wageMode, wageValue);
        World world = playerService.require(worldId);
        WorldPlayer me = lockActive(player, worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        playerService.settle(me, now);
        requireStanding(me, now);

        GameRulesFile.FactoryRule rule = rules.economy().factories().get(type);
        if (playerService.scientistOf(me, now) < rule.scientistRequired()) {
            throw new WorldRuleException(WorldRuleException.Reason.SKILL_REQUIRED,
                    "A fábrica de " + type + " exige Cientista " + rule.scientistRequired());
        }
        if (me.getMoney() < rule.buildCost()) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_ENOUGH_MONEY,
                    "A fábrica custa R$ " + rule.buildCost() + " e você tem R$ " + me.getMoney());
        }
        me.pay(rule.buildCost(), MoneyMove.FABRICA);
        Factory created = new Factory(commandId.toString(), worldId, player.id(), me.getLocationProvinceId(), type,
                wageMode, wageValue, now);
        created.rename(name);
        Factory factory = factories.save(created);

        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.BUILD_FACTORY, worldId, argument, now));
        eventLog.record(worldId, WorldEvent.FACTORY_BUILT, player.id(), commandId, now, Map.of(
                "factoryId", factory.getId(), "type", type.name(), "provinceId", factory.getProvinceId(),
                "cost", rule.buildCost()));
        badges.check(worldId, player.id(), now);
        return applied(commandId, world, player, me, factory, null, now);
    }

    /** Muda o salário da fábrica (só o dono). */
    @Transactional
    public FactoryCommandResult setWage(Player player, UUID commandId, String worldId, String factoryId,
            WageMode mode, long value) {
        String argument = factoryId + ":" + mode + ":" + value;
        Optional<FactoryCommandResult> duplicate = duplicate(player, commandId, WorldCommand.SET_WAGE, worldId,
                argument, factoryId);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        validateWage(mode, value);
        World world = playerService.require(worldId);
        WorldPlayer me = lockActive(player, worldId);
        Factory factory = lockOwned(player, worldId, factoryId);
        OffsetDateTime now = OffsetDateTime.now(clock);

        factory.setWage(mode, value);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.SET_WAGE, worldId, argument, now));
        eventLog.record(worldId, WorldEvent.WAGE_SET, player.id(), commandId, now,
                Map.of("factoryId", factoryId, "mode", mode.name(), "value", value));
        return applied(commandId, world, player, me, factory, null, now);
    }

    /** Põe dinheiro do dono no caixa da fábrica, de onde sai o salário fixo. */
    @Transactional
    public FactoryCommandResult deposit(Player player, UUID commandId, String worldId, String factoryId, long amount) {
        return moveCash(player, commandId, worldId, factoryId, amount, true);
    }

    /** Tira dinheiro do caixa da fábrica para o dono. */
    @Transactional
    public FactoryCommandResult withdraw(Player player, UUID commandId, String worldId, String factoryId,
            long amount) {
        return moveCash(player, commandId, worldId, factoryId, amount, false);
    }

    /** Sobe o nível da fábrica pagando diamantes (só o dono). */
    @Transactional
    public FactoryCommandResult upgrade(Player player, UUID commandId, String worldId, String factoryId) {
        Optional<FactoryCommandResult> duplicate = duplicate(player, commandId, WorldCommand.UPGRADE_FACTORY, worldId,
                factoryId, factoryId);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        WorldPlayer me = lockActive(player, worldId);
        Factory factory = lockOwned(player, worldId, factoryId);
        OffsetDateTime now = OffsetDateTime.now(clock);

        int cost = upgradeCost(factory);
        long xpCost = upgradeXp(factory);
        if (factory.getXp() < xpCost) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_ENOUGH_FACTORY_XP,
                    "Subir para o nível " + (factory.getLevel() + 1) + " pede " + xpCost
                            + " de experiência da fábrica e ela tem " + factory.getXp()
                            + ". A fábrica ganha experiência quando trabalham nela.");
        }
        if (me.getDiamonds() < cost) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_ENOUGH_DIAMONDS,
                    "Subir para o nível " + (factory.getLevel() + 1) + " custa " + cost + " diamantes");
        }
        me.spendDiamonds(cost);
        factory.levelUp(xpCost);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.UPGRADE_FACTORY, worldId, factoryId,
                now));
        eventLog.record(worldId, WorldEvent.FACTORY_UPGRADED, player.id(), commandId, now,
                Map.of("factoryId", factoryId, "level", factory.getLevel(), "diamonds", cost));
        badges.check(worldId, player.id(), now);
        return applied(commandId, world, player, me, factory, null, now);
    }

    /** Troca o nome da fábrica (só o dono, de graça). */
    @Transactional
    public FactoryCommandResult rename(Player player, UUID commandId, String worldId, String factoryId,
            String rawName) {
        String name = cleanName(rawName);
        String argument = factoryId + ":" + name;
        Optional<FactoryCommandResult> duplicate = duplicate(player, commandId, WorldCommand.RENAME_FACTORY, worldId,
                argument, factoryId);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        WorldPlayer me = lockActive(player, worldId);
        Factory factory = lockOwned(player, worldId, factoryId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        factory.rename(name);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.RENAME_FACTORY, worldId, argument,
                now));
        return applied(commandId, world, player, me, factory, null, now);
    }

    /** Troca o ícone da fábrica (só o dono): data URL PNG, JPG ou WEBP já reduzida. */
    @Transactional
    public FactoryCommandResult icon(Player player, UUID commandId, String worldId, String factoryId, String image) {
        String argument = factoryId + ":" + ImageUpload.argument(image);
        Optional<FactoryCommandResult> duplicate = duplicate(player, commandId, WorldCommand.FACTORY_ICON, worldId,
                argument, factoryId);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        ImageUpload.Image upload = ImageUpload.parse(image, rules.factoryGrowth().iconMaxBytes());
        World world = playerService.require(worldId);
        WorldPlayer me = lockActive(player, worldId);
        Factory factory = lockOwned(player, worldId, factoryId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        FactoryIcon icon = icons.findById(factoryId).orElseGet(() -> new FactoryIcon(factoryId));
        icon.replace(upload.contentType(), upload.data());
        icons.save(icon);
        factory.iconChanged(now);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.FACTORY_ICON, worldId, argument, now));
        return applied(commandId, world, player, me, factory, null, now);
    }

    @Transactional(readOnly = true)
    public Optional<Icon> iconOf(String factoryId) {
        return factories.findById(factoryId).filter(f -> f.getIconAt() != null)
                .flatMap(f -> icons.findById(factoryId)
                        .map(i -> new Icon(i.getContentType(), i.getData(), f.getIconAt())));
    }

    /** Pega emprego numa fábrica da província onde o jogador está, se houver vaga. */
    @Transactional
    public FactoryCommandResult takeJob(Player player, UUID commandId, String worldId, String factoryId) {
        Optional<FactoryCommandResult> duplicate = duplicate(player, commandId, WorldCommand.TAKE_JOB, worldId,
                factoryId, factoryId);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        WorldPlayer me = lockActive(player, worldId);
        Factory factory = factories.findByIdForUpdate(factoryId)
                .filter(f -> f.getWorldId().equals(worldId))
                .orElseThrow(() -> new ResourceNotFoundException("Fábrica não encontrada: " + factoryId));
        OffsetDateTime now = OffsetDateTime.now(clock);
        playerService.settle(me, now);

        if (me.getJobFactoryId() != null) {
            throw new WorldRuleException(WorldRuleException.Reason.ALREADY_EMPLOYED,
                    "Você já tem emprego; peça demissão antes");
        }
        requireStanding(me, now);
        requireAt(me, factory);
        if (!factory.isState() && players.countByJobFactoryId(factoryId) >= slots(factory)) {
            throw new WorldRuleException(WorldRuleException.Reason.FACTORY_FULL, "A fábrica não tem vaga");
        }
        me.takeJob(factoryId);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.TAKE_JOB, worldId, factoryId, now));
        eventLog.record(worldId, WorldEvent.JOB_TAKEN, player.id(), commandId, now, Map.of("factoryId", factoryId));
        return applied(commandId, world, player, me, factory, null, now);
    }

    /** Pede demissão, liberando a vaga. */
    @Transactional
    public FactoryCommandResult leaveJob(Player player, UUID commandId, String worldId) {
        Optional<FactoryCommandResult> duplicate = duplicate(player, commandId, WorldCommand.LEAVE_JOB, worldId,
                null, null);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        WorldPlayer me = lockActive(player, worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        String factoryId = me.getJobFactoryId();
        if (factoryId == null) {
            throw new WorldRuleException(WorldRuleException.Reason.NO_JOB, "Você não tem emprego");
        }
        me.leaveJob();
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.LEAVE_JOB, worldId, null, now));
        eventLog.record(worldId, WorldEvent.JOB_LEFT, player.id(), commandId, now, Map.of("factoryId", factoryId));
        return applied(commandId, world, player, me, factories.findById(factoryId).orElse(null), null, now);
    }

    /**
     * Um turno de trabalho no emprego atual: gasta HP, rende XP e produz
     * dinheiro (fábrica de diamante) ou recurso (limitado pela cota diária da
     * província), dividido entre quem trabalha e o dono conforme o salário.
     */
    @Transactional
    public FactoryCommandResult work(Player player, UUID commandId, String worldId) {
        Optional<FactoryCommandResult> duplicate = duplicate(player, commandId, WorldCommand.WORK, worldId, null,
                null);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        Turn turn = turn(world, player.id(), commandId);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.WORK, worldId, null, turn.at()));
        return applied(commandId, world, player, turn.me(), turn.factory(), turn.work(), turn.at());
    }

    private record Turn(WorldPlayer me, Factory factory, WorkView work, OffsetDateTime at) {
    }

    /**
     * Um turno de trabalho de quem tem emprego. Lança {@link WorldRuleException}
     * antes de mexer em dinheiro ou produção quando o turno não pode sair.
     */
    private Turn turn(World world, String accountId, UUID commandId) {
        String worldId = world.getId();
        // Só ids aqui: as entidades são carregadas já bloqueadas, na ordem certa.
        if (!players.existsByWorldIdAndAccountIdAndLeftAtIsNull(worldId, accountId)) {
            throw PlayerService.notInWorld();
        }
        String jobFactoryId = players.findJobFactoryId(worldId, accountId)
                .orElseThrow(() -> new WorldRuleException(WorldRuleException.Reason.NO_JOB, "Você não tem emprego"));
        // Nulo na fábrica do Estado, que não tem dono.
        String ownerId = factories.findOwnerId(jobFactoryId).orElse(null);

        Map<String, WorldPlayer> locked = ownerId == null ? lockPlayers(worldId, accountId)
                : lockPlayers(worldId, accountId, ownerId);
        WorldPlayer me = locked.get(accountId);
        WorldPlayer owner = ownerId == null ? null : locked.get(ownerId);
        if (me == null || !me.isActive()) {
            throw PlayerService.notInWorld();
        }
        if (me.getJobFactoryId() == null) {
            throw new WorldRuleException(WorldRuleException.Reason.NO_JOB, "Você não tem emprego");
        }
        Factory factory = factories.findByIdForUpdate(me.getJobFactoryId()).orElseThrow();
        if (!java.util.Objects.equals(factory.getOwnerAccountId(), ownerId)) {
            throw new IllegalStateException("A fábrica mudou de dono durante o turno");
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        playerService.settle(me, now);
        if (owner != null && owner != me) {
            playerService.settle(owner, now);
        }
        requireStanding(me, now);
        requireAt(me, factory);

        GameRulesFile.Economy economy = rules.economy();
        if (me.getHp() < economy.workHpCost()) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_ENOUGH_HP,
                    "Trabalhar custa " + economy.workHpCost() + " HP e você tem " + me.getHp());
        }
        boolean fixed = factory.getWageMode() == WageMode.FIXED;
        if (fixed && factory.getCash() < factory.getWageValue()) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_ENOUGH_CASH,
                    "O caixa da fábrica não cobre o salário de R$ " + factory.getWageValue());
        }

        int xp = playerService.workXp(me, factory.getLevel(), now);
        WorkView work = factory.isState()
                ? workForState(world, me, factory, economy, xp, now)
                : factory.getType().producesMoney()
                ? workForMoney(world, me, owner, factory, fixed, economy, xp, now)
                : workForResource(world, me, owner, factory, fixed, economy, xp, now);

        me.spendHp(economy.workHpCost());
        xpLog.gain(me, "TRABALHO", xp, now);
        if (!factory.isState()) {
            factory.gainXp((long) xp * rules.factoryGrowth().xpPercent() / 100);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("factoryId", factory.getId());
        data.put("unit", work.unit());
        data.put("produced", work.produced());
        data.put("workerShare", work.workerShare());
        data.put("ownerShare", work.ownerShare());
        data.put("wagePaid", work.wagePaid());
        if (work.diamonds() > 0) {
            data.put("diamonds", work.diamonds());
        }
        if (work.ownerLost() > 0) {
            data.put("ownerLost", work.ownerLost());
        }
        eventLog.record(worldId, WorldEvent.WORKED, accountId, commandId, now, data);
        badges.check(worldId, accountId, now);
        return new Turn(me, factory, work, now);
    }

    // ------------------------------------------------------ trabalho automático

    /** Modo automático (Docs/06, T3): por tantas horas do jogo, um turno a cada tantos minutos do jogo. */
    static final int AUTO_WORK_HOURS = 24;
    static final int AUTO_WORK_MINUTES = 10;

    /**
     * Estado do automático. {@code stoppedBy}: por que o último parou antes
     * do fim (NO_JOB, NOT_AT_FACTORY, NOT_ENOUGH_CASH, TRAVELING); nulo se
     * terminou ou foi desligado.
     */
    public record AutoWorkView(boolean active, OffsetDateTime until, OffsetDateTime nextAt, int turns,
            String stoppedBy, int everyMinutes) {
    }

    @Transactional(readOnly = true)
    public AutoWorkView autoWork(Player player, String worldId) {
        return autoView(requireActive(player, worldId));
    }

    /** Liga o automático: precisa de emprego e estar na província da fábrica. */
    @Transactional
    public AutoWorkView startAutoWork(Player player, UUID commandId, String worldId) {
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isPresent()) {
            if (!previous.get().sameAction(player.id(), WorldCommand.AUTO_WORK, worldId, null)) {
                throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
            }
            return autoWork(player, worldId);
        }
        playerService.require(worldId);
        WorldPlayer me = lockActive(player, worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        playerService.settle(me, now);
        if (me.getJobFactoryId() == null) {
            throw new WorldRuleException(WorldRuleException.Reason.NO_JOB, "Você não tem emprego");
        }
        Factory factory = factories.findById(me.getJobFactoryId()).orElseThrow();
        requireStanding(me, now);
        requireAt(me, factory);
        me.startAutoWork(now, now.plus(rules.gameMinutes(AUTO_WORK_HOURS * 60L)));
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.AUTO_WORK, worldId, null, now));
        return autoView(me);
    }

    @Transactional
    public AutoWorkView stopAutoWork(Player player, String worldId) {
        WorldPlayer me = lockActive(player, worldId);
        if (me.getAutoWorkNextAt() != null) {
            me.stopAutoWork(null);
        }
        return autoView(me);
    }

    /** Jogadores com turno automático vencido (o tique do relógio chama um por um). */
    @Transactional(readOnly = true)
    public List<Due> dueAutoWork() {
        return players.findDueAutoWork(OffsetDateTime.now(clock)).stream()
                .map(p -> new Due(p.getWorldId(), p.getAccountId()))
                .toList();
    }

    public record Due(String worldId, String accountId) {
    }

    /**
     * Um turno automático. Sem HP o turno é pulado e tenta de novo no próximo;
     * sem emprego, fora da província, viajando ou sem caixa para o salário, o
     * automático para e guarda o motivo.
     */
    @Transactional
    public void autoTurn(String worldId, String accountId) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldPlayer peek = players.findById(new WorldPlayerKey(worldId, accountId)).orElse(null);
        if (peek == null || peek.getAutoWorkNextAt() == null || peek.getAutoWorkNextAt().isAfter(now)) {
            return;
        }
        World world = playerService.require(worldId);
        boolean worked = false;
        String stop = null;
        if (!now.isBefore(peek.getAutoWorkUntil())) {
            players.findByIdForUpdate(worldId, accountId).ifPresent(me -> me.stopAutoWork(null));
            return;
        }
        try {
            turn(world, accountId, null);
            worked = true;
        } catch (WorldRuleException exception) {
            if (exception.getReason() != WorldRuleException.Reason.NOT_ENOUGH_HP) {
                stop = exception.getReason().name();
            }
        }
        WorldPlayer me = players.findByIdForUpdate(worldId, accountId).orElseThrow();
        if (!me.isActive()) {
            me.stopAutoWork("LEFT_WORLD");
        } else if (stop != null) {
            me.stopAutoWork(stop);
        } else {
            OffsetDateTime next = now.plus(rules.gameMinutes(AUTO_WORK_MINUTES));
            if (next.isBefore(me.getAutoWorkUntil())) {
                me.autoWorked(next, worked);
            } else {
                me.autoWorked(null, worked);
                me.stopAutoWork(null);
            }
        }
    }

    private AutoWorkView autoView(WorldPlayer me) {
        return new AutoWorkView(me.getAutoWorkNextAt() != null, me.getAutoWorkUntil(), me.getAutoWorkNextAt(),
                me.getAutoWorkTurns(), me.getAutoWorkStop(), AUTO_WORK_MINUTES);
    }

    // -------------------------------------------------------------- produção

    /**
     * Turno na fábrica do Estado: a de diamante rende o dinheiro da fórmula
     * normal (sem imposto e sem diamantes); a de recurso produz como as outras,
     * gasta a cota da província, e o Estado compra tudo pelo preço fixo das
     * regras. Quem trabalha fica com a porcentagem das regras (mais a classe,
     * sobre a parte dele) e o resto vai ao tesouro do país dono da província.
     */
    private WorkView workForState(World world, WorldPlayer me, Factory factory, GameRulesFile.Economy economy,
            int xp, OffsetDateTime now) {
        GameRulesFile.StateFactories state = rules.stateFactories();
        WorldProvince province = provinces.findByIdForUpdate(world.getId(), factory.getProvinceId()).orElseThrow();
        long value;
        long classBp;
        Long quotaLeft = null;
        if (factory.getType().producesMoney()) {
            long base = Production.diamondBase(economy.diamondBase(), economy.diamondBaseGrowthBp(),
                    economy.diamondBaseMaxLevel(), factory.getLevel());
            value = Production.diamondTurn(base, me.getLevel(), economy.incomeBonusPerPlayerLevelBp(),
                    playerService.scientistOf(me, now), economy.scientistIncomeBp(), regionBonusBp(world, factory), 0,
                    indices.developmentDiamondBp(indices.of(world.getId(), factory.getProvinceId(),
                            BuildingType.ESTRADA)),
                    0, 0).net();
            classBp = me.hasClass(PlayerClass.BUROCRACIA) ? rules.classes().bureaucracyDiamondBp() : 0;
        } else {
            Resource resource = factory.getType().resource();
            long day = world.getDaysProcessed();
            long left = economy.provinceDailyQuota() - province.quotaUsed(resource, day);
            if (left <= 0) {
                throw new WorldRuleException(WorldRuleException.Reason.QUOTA_EXHAUSTED,
                        "A cota de " + resource + " desta província acabou hoje");
            }
            long units = Production.resourceUnits(economy.resourceUnitsPerFactoryLevel(),
                    factory.getLevel(), playerService.scientistOf(me, now), economy.scientistProductionBp(),
                    indices.developmentResourceBp(indices.of(world.getId(), factory.getProvinceId(),
                            BuildingType.ESTRADA)));
            long produced = Math.min(left, units + units * regionBonusBp(world, factory) / 10_000);
            province.consumeQuota(resource, day, produced);
            quotaLeft = left - produced;
            value = produced * state.resourcePrice();
            classBp = me.hasClass(PlayerClass.BUROCRACIA) ? rules.classes().bureaucracyResourceBp() : 0;
        }
        long mine = Production.workerShare(value, state.workerPercent());
        long treasury = value - mine;
        long workerShare = mine + Production.classBonus(mine, classBp);
        me.earn(workerShare, MoneyMove.TRABALHO);
        if (treasury > 0) {
            countries.addTreasury(world.getId(), province.getCountryId(), treasury);
        }
        return new WorkView(MONEY, value, workerShare, treasury, 0, 0, quotaLeft, economy.workHpCost(), xp, 0);
    }

    private WorkView workForMoney(World world, WorldPlayer me, WorldPlayer owner, Factory factory, boolean fixed,
            GameRulesFile.Economy economy, int xp, OffsetDateTime now) {
        long base = Production.diamondBase(economy.diamondBase(), economy.diamondBaseGrowthBp(),
                economy.diamondBaseMaxLevel(), factory.getLevel());
        WorldProvince province = provinces.findByIdForUpdate(world.getId(), factory.getProvinceId()).orElseThrow();
        // Imposto do país dono da província (lei de Imposto), menos o Especialista em Impostos de quem trabalha.
        int taxPercent = countries.findById(new com.warzation.domain.world.WorldKey(world.getId(),
                province.getCountryId())).map(c -> c.tax(factory.getType())).orElse(0);
        long taxBp = Math.max(0, taxPercent * 100L
                - (long) me.passive(com.warzation.domain.skill.Passive.IMPOSTOS) * rules.skills().impostosBpPerPoint());
        // Édito entra quando o sistema existir. A classe vem por último, abaixo.
        Production.DiamondTurn turn = Production.diamondTurn(base, me.getLevel(),
                economy.incomeBonusPerPlayerLevelBp(), playerService.scientistOf(me, now), economy.scientistIncomeBp(),
                regionBonusBp(world, factory), taxBp,
                indices.developmentDiamondBp(indices.of(world.getId(), factory.getProvinceId(), BuildingType.ESTRADA)),
                0, 0);
        long net = turn.net();
        if (turn.tax() > 0) {
            countries.addTreasury(world.getId(), province.getCountryId(), turn.tax());
        }
        long classBp = me.hasClass(PlayerClass.BUROCRACIA) ? rules.classes().bureaucracyDiamondBp() : 0;
        long workerShare;
        long ownerShare;
        long wagePaid = 0;
        if (fixed) {
            // Salário fixo: o trabalhador recebe o salário e o bônus da classe fica com a fábrica (Sınıf Sistemi).
            wagePaid = factory.getWageValue();
            factory.withdraw(wagePaid);
            workerShare = wagePaid;
            ownerShare = net + Production.classBonus(net, classBp);
        } else {
            // Porcentagem: a classe vem por último, sobre a parte de quem trabalha (Docs/01, seção 5.1).
            long mine = me == owner ? net : Production.workerShare(net, factory.getWageValue());
            ownerShare = net - mine;
            workerShare = mine + Production.classBonus(mine, classBp);
        }
        long income = fixed ? ownerShare : workerShare + ownerShare;
        me.earn(workerShare, MoneyMove.TRABALHO);
        owner.earn(ownerShare, MoneyMove.FABRICA);

        // Os diamantes vão sempre para quem trabalha, até a cota diária da província.
        long day = world.getDaysProcessed();
        long diamondsLeft = Math.max(0, economy.provinceDailyDiamondQuota() - province.diamondQuotaUsed(day));
        int diamonds = (int) Math.min(economy.diamondsPerTurn(), diamondsLeft);
        me.addDiamonds(diamonds);
        province.consumeDiamondQuota(day, diamonds);
        return new WorkView(MONEY, income, workerShare, ownerShare, 0, wagePaid, diamondsLeft - diamonds,
                economy.workHpCost(), xp, diamonds);
    }

    private WorkView workForResource(World world, WorldPlayer me, WorldPlayer owner, Factory factory, boolean fixed,
            GameRulesFile.Economy economy, int xp, OffsetDateTime now) {
        Resource resource = factory.getType().resource();
        WorldProvince province = provinces.findByIdForUpdate(world.getId(), factory.getProvinceId()).orElseThrow();
        long day = world.getDaysProcessed();
        long left = economy.provinceDailyQuota() - province.quotaUsed(resource, day);
        if (left <= 0) {
            throw new WorldRuleException(WorldRuleException.Reason.QUOTA_EXHAUSTED,
                    "A cota de " + resource + " desta província acabou hoje");
        }
        long units = Production.resourceUnits(economy.resourceUnitsPerFactoryLevel(),
                factory.getLevel(), playerService.scientistOf(me, now), economy.scientistProductionBp(),
                indices.developmentResourceBp(indices.of(world.getId(), factory.getProvinceId(), BuildingType.ESTRADA)));
        // Bônus da região sobre a produção; a ordem exata nas fábricas de recurso é a levantar.
        long produced = Math.min(left, units + units * regionBonusBp(world, factory) / 10_000);

        long workerShare = fixed ? 0 : Production.workerShare(produced, factory.getWageValue());
        long ownerShare = produced - workerShare;
        if (me == owner) {
            workerShare += ownerShare;
            ownerShare = 0;
        }
        // Burocracia: +10% sobre a parte de quem trabalha; com salário fixo, fica com a fábrica (Sınıf Sistemi).
        // Provisório: o bônus da classe não gasta a cota da província.
        long classBp = me.hasClass(PlayerClass.BUROCRACIA) ? rules.classes().bureaucracyResourceBp() : 0;
        long classExtra;
        if (fixed && me != owner) {
            classExtra = Production.classBonus(produced, classBp);
            ownerShare += classExtra;
        } else {
            classExtra = Production.classBonus(workerShare, classBp);
            workerShare += classExtra;
        }
        long workerRoom = playerService.warehouseRoom(me, resource, now);
        if (workerShare > workerRoom) {
            throw new WorldRuleException(WorldRuleException.Reason.WAREHOUSE_FULL,
                    "Seu armazém tem espaço para " + Math.max(0, workerRoom) + " e sua parte é " + workerShare);
        }
        long ownerKept = Math.min(ownerShare, playerService.warehouseRoom(owner, resource, now));

        long wagePaid = 0;
        if (fixed) {
            wagePaid = factory.getWageValue();
            factory.withdraw(wagePaid);
            me.earn(wagePaid, MoneyMove.TRABALHO);
        }
        me.store(resource, workerShare);
        owner.store(resource, ownerKept);
        province.consumeQuota(resource, day, produced);
        return new WorkView(resource.name(), produced + classExtra, workerShare, ownerKept, ownerShare - ownerKept,
                wagePaid,
                left - produced, economy.workHpCost(), xp, 0);
    }

    // ------------------------------------------------------------- auxiliares

    /** Bônus da região da província da fábrica para o tipo dela (cenário). */
    private int regionBonusBp(World world, Factory factory) {
        return scenarios.get(world.getScenarioId()).province(factory.getProvinceId())
                .map(p -> p.factoryBonusBp(factory.getType()))
                .orElse(0);
    }

    private FactoryCommandResult moveCash(Player player, UUID commandId, String worldId, String factoryId,
            long amount, boolean deposit) {
        String type = deposit ? WorldCommand.FACTORY_DEPOSIT : WorldCommand.FACTORY_WITHDRAW;
        String argument = factoryId + ":" + amount;
        Optional<FactoryCommandResult> duplicate = duplicate(player, commandId, type, worldId, argument, factoryId);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        if (amount < 1) {
            throw new InvalidCommandException("Comando inválido", Map.of("amount", "precisa ser ao menos 1"));
        }
        World world = playerService.require(worldId);
        WorldPlayer me = lockActive(player, worldId);
        Factory factory = lockOwned(player, worldId, factoryId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (deposit) {
            if (me.getMoney() < amount) {
                throw new WorldRuleException(WorldRuleException.Reason.NOT_ENOUGH_MONEY,
                        "Você tem R$ " + me.getMoney());
            }
            me.pay(amount, MoneyMove.FABRICA);
            factory.deposit(amount);
        } else {
            if (factory.getCash() < amount) {
                throw new WorldRuleException(WorldRuleException.Reason.NOT_ENOUGH_CASH,
                        "O caixa da fábrica tem R$ " + factory.getCash());
            }
            factory.withdraw(amount);
            me.earn(amount, MoneyMove.FABRICA);
        }
        commands.save(WorldCommand.action(commandId, player.id(), type, worldId, argument, now));
        eventLog.record(worldId, WorldEvent.FACTORY_CASH, player.id(), commandId, now,
                Map.of("factoryId", factoryId, "amount", deposit ? amount : -amount));
        return applied(commandId, world, player, me, factory, null, now);
    }

    private static void validateWage(WageMode mode, long value) {
        if (value < 0) {
            throw new InvalidCommandException("Comando inválido", Map.of("wageValue", "não pode ser negativo"));
        }
        if (mode == WageMode.PERCENT && value > 100) {
            throw new InvalidCommandException("Comando inválido", Map.of("wageValue", "porcentagem de 0 a 100"));
        }
    }

    /** O jogador precisa ter chegado (não estar em viagem). */
    private static void requireStanding(WorldPlayer me, OffsetDateTime now) {
        if (me.isTravelingAt(now)) {
            throw new WorldRuleException(WorldRuleException.Reason.TRAVELING,
                    "Você está viajando; chega em " + me.getTravelArrivesAt());
        }
    }

    private static void requireAt(WorldPlayer me, Factory factory) {
        if (!me.getLocationProvinceId().equals(factory.getProvinceId())) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_AT_FACTORY,
                    "Você precisa estar na província da fábrica (" + factory.getProvinceId() + ")");
        }
    }

    private int slots(Factory factory) {
        return rules.economy().workerSlotsBase() + factory.getLevel();
    }

    private int upgradeCost(Factory factory) {
        return rules.economy().upgradeDiamondsPerLevel() * factory.getLevel();
    }

    private long upgradeXp(Factory factory) {
        return (long) rules.factoryGrowth().xpPerLevel() * factory.getLevel();
    }

    /** Nome da fábrica: espaços juntos, entre o mínimo e o máximo das regras. */
    private String cleanName(String raw) {
        String name = raw == null ? "" : raw.strip().replaceAll("\\s+", " ");
        GameRulesFile.FactoryGrowth growth = rules.factoryGrowth();
        if (name.length() < growth.nameMin() || name.length() > growth.nameMax()) {
            throw new com.warzation.application.InvalidCommandException("Comando inválido",
                    Map.of("name", "de " + growth.nameMin() + " a " + growth.nameMax() + " caracteres"));
        }
        return name;
    }

    /** Nome que aparece nas telas: o do dono ou o automático. */
    static String displayName(Factory factory, String provinceName) {
        if (factory.getName() != null) {
            return factory.getName();
        }
        String kind = switch (factory.getType()) {
            case DIAMANTE -> "diamante";
            case COURO -> "couro";
            case TRM -> "TRM";
            case PETROLEO -> "petróleo";
            case OURO -> "ouro";
        };
        return (factory.isState() ? "Fábrica do Estado de " : "Fábrica de ") + kind + " em " + provinceName;
    }

    /** Bloqueia os jogadores em ordem de conta; o mesmo jogador aparece uma vez. */
    private Map<String, WorldPlayer> lockPlayers(String worldId, String... accountIds) {
        Map<String, WorldPlayer> locked = new TreeMap<>();
        for (String id : new java.util.TreeSet<>(List.of(accountIds))) {
            players.findByIdForUpdate(worldId, id).ifPresent(p -> locked.put(id, p));
        }
        return locked;
    }

    private WorldPlayer lockActive(Player player, String worldId) {
        return players.findByIdForUpdate(worldId, player.id())
                .filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
    }

    private WorldPlayer requireActive(Player player, String worldId) {
        return players.findById(new WorldPlayerKey(worldId, player.id()))
                .filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
    }

    private Factory requireFactory(String worldId, String factoryId) {
        return factories.findById(factoryId)
                .filter(f -> f.getWorldId().equals(worldId))
                .orElseThrow(() -> new ResourceNotFoundException("Fábrica não encontrada: " + factoryId));
    }

    private Factory lockOwned(Player player, String worldId, String factoryId) {
        Factory factory = factories.findByIdForUpdate(factoryId)
                .filter(f -> f.getWorldId().equals(worldId))
                .orElseThrow(() -> new ResourceNotFoundException("Fábrica não encontrada: " + factoryId));
        if (!factory.isOwnedBy(player.id())) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_FACTORY_OWNER, "A fábrica não é sua");
        }
        return factory;
    }

    private FactoryCommandResult applied(UUID commandId, World world, Player player, WorldPlayer me,
            Factory factory, WorkView work, OffsetDateTime now) {
        return new FactoryCommandResult(commandId, WorldCommandResult.Status.APPLIED,
                playerService.view(world, player, me, now), factory == null ? null : view(world, factory), work);
    }

    private Optional<FactoryCommandResult> duplicate(Player player, UUID commandId, String type, String worldId,
            String argument, String factoryId) {
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isEmpty()) {
            return Optional.empty();
        }
        if (!previous.get().sameAction(player.id(), type, worldId, argument)) {
            throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
        }
        World world = playerService.require(worldId);
        WorldPlayer me = players.findById(new WorldPlayerKey(worldId, player.id())).orElseThrow();
        String shown = factoryId != null ? factoryId : me.getJobFactoryId();
        FactoryView factory = shown == null ? null : factories.findById(shown).map(f -> view(world, f)).orElse(null);
        return Optional.of(new FactoryCommandResult(commandId, WorldCommandResult.Status.DUPLICATE,
                playerService.view(world, player, me, OffsetDateTime.now(clock)), factory, null));
    }

    private FactoryView view(World world, Factory factory) {
        LoadedScenario scenario = scenarios.get(world.getScenarioId());
        PlayerView.Place owner = factory.isState() ? null
                : new PlayerView.Place(factory.getOwnerAccountId(), accounts.findById(factory.getOwnerAccountId())
                        .map(Account::getName).orElse(factory.getOwnerAccountId()));
        Resource resource = factory.getType().resource();
        return new FactoryView(
                factory.getId(),
                factory.getType().name(),
                resource == null ? null : resource.name(),
                PlayerService.place(scenario, factory.getProvinceId()),
                owner,
                factory.getLevel(),
                new FactoryView.Wage(factory.getWageMode().name(), factory.getWageValue()),
                factory.getCash(),
                (int) players.countByJobFactoryId(factory.getId()),
                factory.isState() ? 0 : slots(factory),
                factory.isState() ? 0 : upgradeCost(factory),
                factory.isState(),
                displayName(factory, PlayerService.place(scenario, factory.getProvinceId()).name()),
                factory.getName() != null,
                factory.getXp(),
                factory.isState() ? 0 : upgradeXp(factory),
                factory.getIconAt() == null ? null : factory.getIconAt().toEpochSecond());
    }
}
