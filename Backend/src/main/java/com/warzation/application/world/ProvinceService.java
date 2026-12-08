package com.warzation.application.world;

import com.warzation.domain.world.MoneyMove;
import com.warzation.application.CommandConflictException;
import com.warzation.application.InvalidCommandException;
import com.warzation.application.ResourceNotFoundException;
import com.warzation.application.map.ScenarioCatalog;
import com.warzation.application.map.ScenarioFile;
import com.warzation.application.player.Player;
import com.warzation.application.rules.GameRules;
import com.warzation.application.rules.GameRulesFile;
import com.warzation.domain.economy.Resource;
import com.warzation.domain.politics.AcademicRequest;
import com.warzation.domain.politics.AcademicRequestRepository;
import com.warzation.domain.province.BuildingMath;
import com.warzation.domain.province.BuildingType;
import com.warzation.domain.province.ProvinceIndex;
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
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Província: tesouro, prédios e carreira acadêmica (Docs/01, seção 7).
 * O tesouro da província paga os prédios; quem constrói não gasta do bolso.
 */
@Service
public class ProvinceService {

    private final WorldProvinceRepository provinces;
    private final WorldCountryRepository countries;
    private final WorldPlayerRepository players;
    private final WorldCommandRepository commands;
    private final WorldEventLog eventLog;
    private final ScenarioCatalog scenarios;
    private final PlayerService playerService;
    private final IndexService indices;
    private final GameRules rules;
    private final Clock clock;
    private final Offices offices;
    private final AcademicRequestRepository academicRequests;

    public ProvinceService(
            WorldProvinceRepository provinces,
            WorldCountryRepository countries,
            WorldPlayerRepository players,
            WorldCommandRepository commands,
            WorldEventLog eventLog,
            ScenarioCatalog scenarios,
            PlayerService playerService,
            IndexService indices,
            GameRules rules,
            Clock clock,
            Offices offices,
            AcademicRequestRepository academicRequests) {
        this.offices = offices;
        this.academicRequests = academicRequests;
        this.provinces = provinces;
        this.countries = countries;
        this.players = players;
        this.commands = commands;
        this.eventLog = eventLog;
        this.scenarios = scenarios;
        this.playerService = playerService;
        this.indices = indices;
        this.rules = rules;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ProvinceView view(String worldId, String provinceId) {
        World world = playerService.require(worldId);
        return view(world, requireProvince(worldId, provinceId), OffsetDateTime.now(clock));
    }

    /** Doa dinheiro e recursos do próprio armazém ao tesouro da província. */
    @Transactional
    public ProvinceCommandResult donate(Player player, UUID commandId, String worldId, String provinceId, long money,
            Map<Resource, Long> resources) {
        String argument = provinceId + ":" + money + ":" + resources.get(Resource.COURO) + ":"
                + resources.get(Resource.TRM) + ":" + resources.get(Resource.PETROLEO) + ":"
                + resources.get(Resource.OURO);
        Optional<ProvinceCommandResult> duplicate = duplicate(player, commandId, WorldCommand.DONATE_PROVINCE,
                worldId, provinceId, argument);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        Map<String, String> problems = new LinkedHashMap<>();
        if (money < 0) {
            problems.put("money", "não pode ser negativo");
        }
        resources.forEach((resource, amount) -> {
            if (amount < 0) {
                problems.put(field(resource), "não pode ser negativo");
            }
        });
        if (problems.isEmpty() && money == 0 && resources.values().stream().allMatch(amount -> amount == 0)) {
            problems.put("money", "doe pelo menos um real ou uma unidade");
        }
        if (!problems.isEmpty()) {
            throw new InvalidCommandException("Comando inválido", problems);
        }
        World world = playerService.require(worldId);
        requireProvince(worldId, provinceId);
        // Ordem de bloqueio: jogador, depois província.
        WorldPlayer me = lockActive(player, worldId);
        WorldProvince province = provinces.findByIdForUpdate(worldId, provinceId).orElseThrow();
        OffsetDateTime now = OffsetDateTime.now(clock);
        playerService.settle(me, now);

        if (me.getMoney() < money) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_ENOUGH_MONEY,
                    "Você tem R$ " + me.getMoney() + " e quer doar R$ " + money);
        }
        for (Map.Entry<Resource, Long> entry : resources.entrySet()) {
            if (me.stock(entry.getKey()) < entry.getValue()) {
                throw new WorldRuleException(WorldRuleException.Reason.NOT_ENOUGH_RESOURCES,
                        "Você tem " + me.stock(entry.getKey()) + " de " + entry.getKey() + " no armazém");
            }
        }
        me.pay(money, MoneyMove.PROVINCIA);
        resources.forEach(me::take);
        province.changeTreasury(money, resources);

        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.DONATE_PROVINCE, worldId, argument,
                now));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("provinceId", provinceId);
        data.put("money", money);
        resources.forEach((resource, amount) -> data.put(resource.name(), amount));
        eventLog.record(worldId, WorldEvent.PROVINCE_DONATION, player.id(), commandId, now, data);
        return new ProvinceCommandResult(commandId, WorldCommandResult.Status.APPLIED, view(world, province, now),
                playerService.view(world, player, me, now));
    }

    /**
     * Constrói {@code count} prédios do tipo, pagos pelo tesouro da província.
     * Provisório até a política (Etapa A2): qualquer cidadão do país dono
     * constrói; depois, só governador, chefe de Estado e Ministro de Urbanismo.
     */
    @Transactional
    public ProvinceCommandResult build(Player player, UUID commandId, String worldId, String provinceId,
            BuildingType type, int count) {
        String argument = provinceId + ":" + type.name() + ":" + count;
        Optional<ProvinceCommandResult> duplicate = duplicate(player, commandId, WorldCommand.BUILD, worldId,
                provinceId, argument);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        GameRulesFile.Buildings buildings = rules.buildings();
        if (count < 1 || count > buildings.maxPerAction()) {
            throw new InvalidCommandException("Comando inválido",
                    Map.of("count", "de 1 a " + buildings.maxPerAction()));
        }
        World world = playerService.require(worldId);
        requireProvince(worldId, provinceId);
        WorldPlayer me = lockActive(player, worldId);
        WorldProvince province = provinces.findByIdForUpdate(worldId, provinceId).orElseThrow();
        OffsetDateTime now = OffsetDateTime.now(clock);
        playerService.settle(me, now);

        if (!offices.canBuild(worldId, provinceId, province.getCountryId(), player.id())) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_A_BUILDER,
                    "Constroem aqui o governador da província, o chefe de Estado e o Ministro de Urbanismo");
        }
        int existing = province.buildings(type);
        GameRulesFile.BuildingRule rule = buildings.types().get(type);
        long money = price(rule.money(), existing, count);
        Map<Resource, Long> cost = new EnumMap<>(Resource.class);
        rule.resources().forEach((resource, base) -> cost.put(resource, price(base, existing, count)));
        List<String> missing = new ArrayList<>();
        if (province.treasuryMoney() < money) {
            missing.add("R$ " + money + " (tem " + province.treasuryMoney() + ")");
        }
        cost.forEach((resource, amount) -> {
            if (province.treasury(resource) < amount) {
                missing.add(amount + " de " + resource + " (tem " + province.treasury(resource) + ")");
            }
        });
        if (!missing.isEmpty()) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_ENOUGH_TREASURY,
                    "O tesouro da província não cobre " + count + " " + type + ": falta " + String.join(", ", missing));
        }
        Map<Resource, Long> spend = new EnumMap<>(Resource.class);
        cost.forEach((resource, amount) -> spend.put(resource, -amount));
        province.changeTreasury(-money, spend);
        province.addBuildings(type, count);

        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.BUILD, worldId, argument, now));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("provinceId", provinceId);
        data.put("type", type.name());
        data.put("count", count);
        data.put("total", existing + count);
        data.put("money", money);
        cost.forEach((resource, amount) -> data.put(resource.name(), amount));
        eventLog.record(worldId, WorldEvent.BUILT, player.id(), commandId, now, data);
        return new ProvinceCommandResult(commandId, WorldCommandResult.Status.APPLIED, view(world, province, now),
                playerService.view(world, player, me, now));
    }

    /**
     * Pede a carreira acadêmica numa província (ou, com {@code provinceId}
     * nulo, cancela a carreira e o pedido). O pedido espera o chefe de Estado
     * ou o Ministro da Educação do país dono ({@link GovernmentService}); um
     * novo pedido troca o anterior. Vale para os upgrades que começarem depois.
     */
    @Transactional
    public PlayerCommandResult setAcademic(Player player, UUID commandId, String worldId, String provinceId) {
        String argument = provinceId == null ? "-" : provinceId;
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isPresent()) {
            if (!previous.get().sameAction(player.id(), WorldCommand.SET_ACADEMIC, worldId, argument)) {
                throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
            }
            World world = playerService.require(worldId);
            WorldPlayer me = players.findById(new WorldPlayerKey(worldId, player.id())).orElseThrow();
            return new PlayerCommandResult(commandId, WorldCommandResult.Status.DUPLICATE,
                    playerService.view(world, player, me, OffsetDateTime.now(clock)));
        }
        World world = playerService.require(worldId);
        if (provinceId != null) {
            requireProvince(worldId, provinceId);
        }
        WorldPlayer me = lockActive(player, worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        playerService.settle(me, now);
        Optional<AcademicRequest> pending = academicRequests.findById(new AcademicRequest.Key(worldId, player.id()));
        if (provinceId == null) {
            me.setAcademicProvince(null);
            pending.ifPresent(academicRequests::delete);
        } else if (pending.isPresent()) {
            pending.get().replace(provinceId, now);
        } else {
            academicRequests.save(new AcademicRequest(worldId, player.id(), provinceId, now));
        }

        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.SET_ACADEMIC, worldId, argument, now));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("provinceId", provinceId);
        eventLog.record(worldId, provinceId == null ? WorldEvent.ACADEMIC_CAREER_SET
                : WorldEvent.ACADEMIC_CAREER_REQUESTED, player.id(), commandId, now, data);
        return new PlayerCommandResult(commandId, WorldCommandResult.Status.APPLIED,
                playerService.view(world, player, me, now));
    }

    // ------------------------------------------------------------- auxiliares

    private long price(long base, int existing, int count) {
        GameRulesFile.Buildings b = rules.buildings();
        return BuildingMath.total(base, existing, count, b.priceStepPercent(), b.priceStepEvery());
    }

    private ProvinceView view(World world, WorldProvince province, OffsetDateTime now) {
        String worldId = world.getId();
        ScenarioFile.Province definition = scenarios.get(world.getScenarioId()).province(province.getId())
                .orElseThrow();
        WorldCountry country = countries.findById(new WorldKey(worldId, province.getCountryId())).orElseThrow();
        long here = players.findActive(worldId).stream()
                .filter(p -> p.locationAt(now).equals(province.getId()))
                .count();
        List<ProvinceView.Deposit> deposits = definition.deposits() == null ? List.of()
                : definition.deposits().stream()
                        .map(d -> new ProvinceView.Deposit(d.resource().name(), d.abundance().name()))
                        .toList();
        Map<BuildingType, ProvinceIndex> provinceIndices = indices.all(worldId).get(province.getId());
        List<ProvinceView.Building> buildings = new ArrayList<>();
        for (BuildingType type : BuildingType.values()) {
            GameRulesFile.BuildingRule rule = rules.buildings().types().get(type);
            int count = province.buildings(type);
            Map<String, Long> next = new LinkedHashMap<>();
            rule.resources().forEach((resource, base) -> next.put(resource.name(), price(base, count, 1)));
            buildings.add(new ProvinceView.Building(type.name(),
                    provinceIndices.getOrDefault(type, ProvinceIndex.ZERO).label(), count,
                    price(rule.money(), count, 1), next));
        }
        return new ProvinceView(province.getId(), definition.name(), country.getId(), country.getName(),
                definition.terrain(), Boolean.TRUE.equals(definition.coastal()), deposits, (int) here, buildings,
                new ProvinceView.Treasury(province.treasuryMoney(), province.treasury(Resource.COURO),
                        province.treasury(Resource.TRM), province.treasury(Resource.PETROLEO),
                        province.treasury(Resource.OURO)),
                factoryBonus(definition));
    }

    private static Map<String, Integer> factoryBonus(ScenarioFile.Province definition) {
        Map<String, Integer> bonus = new LinkedHashMap<>();
        for (com.warzation.domain.economy.FactoryType type : com.warzation.domain.economy.FactoryType.values()) {
            bonus.put(type.name(), definition.factoryBonusBp(type) / 100);
        }
        return bonus;
    }

    private Optional<ProvinceCommandResult> duplicate(Player player, UUID commandId, String type, String worldId,
            String provinceId, String argument) {
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isEmpty()) {
            return Optional.empty();
        }
        if (!previous.get().sameAction(player.id(), type, worldId, argument)) {
            throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
        }
        World world = playerService.require(worldId);
        WorldPlayer me = players.findById(new WorldPlayerKey(worldId, player.id())).orElseThrow();
        OffsetDateTime now = OffsetDateTime.now(clock);
        return Optional.of(new ProvinceCommandResult(commandId, WorldCommandResult.Status.DUPLICATE,
                view(world, requireProvince(worldId, provinceId), now), playerService.view(world, player, me, now)));
    }

    private WorldProvince requireProvince(String worldId, String provinceId) {
        return provinces.findById(new WorldKey(worldId, provinceId))
                .orElseThrow(() -> new ResourceNotFoundException("Província não encontrada: " + provinceId));
    }

    private WorldPlayer lockActive(Player player, String worldId) {
        return players.findByIdForUpdate(worldId, player.id())
                .filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
    }

    /** Nome do campo da requisição de cada recurso, para os erros de validação. */
    public static String field(Resource resource) {
        return resource.name().toLowerCase(java.util.Locale.ROOT);
    }
}
