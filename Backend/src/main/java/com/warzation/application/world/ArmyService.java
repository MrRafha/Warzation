package com.warzation.application.world;

import com.warzation.domain.world.MoneyMove;
import com.warzation.application.CommandConflictException;
import com.warzation.application.InvalidCommandException;
import com.warzation.application.player.Player;
import com.warzation.application.rules.GameRules;
import com.warzation.application.rules.GameRulesFile;
import com.warzation.domain.economy.Resource;
import com.warzation.domain.military.ArmyUnit;
import com.warzation.domain.military.ArmyUnitRepository;
import com.warzation.domain.military.UnitType;
import com.warzation.domain.skill.Skill;
import com.warzation.domain.world.WorldCommand;
import com.warzation.domain.world.WorldCommandRepository;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Quartel do jogador (Docs/01, seção 9.1): treina unidades na hora, com
 * dinheiro e recursos do armazém, no exército principal ou na reserva;
 * dispensa sem devolver nada e move entre os dois. O principal cabe
 * 400 + nível do Quartel unidades; a reserva, metade.
 */
@Service
public class ArmyService {

    public enum Target { MAIN, RESERVE }

    public record UnitView(UnitType unit, int power, long money, Map<Resource, Long> resources, int quartelLevel,
            boolean unlocked, long main, long reserve) {
    }

    public record ArmyView(int quartelLevel, long capacity, long reserveCapacity, long mainUnits, long reserveUnits,
            /** Poder bruto: poder × unidades do exército principal. */
            long power,
            /** Desconto do Suprimento no treino, em pontos-base. */
            int discountBp, List<UnitView> units) {
    }

    public record ArmyResult(UUID commandId, WorldCommandResult.Status status, ArmyView army) {
    }

    private final ArmyUnitRepository units;
    private final WorldPlayerRepository players;
    private final WorldCommandRepository commands;
    private final PlayerService playerService;
    private final WorldEventLog eventLog;
    private final GameRules rules;
    private final Clock clock;

    public ArmyService(ArmyUnitRepository units, WorldPlayerRepository players, WorldCommandRepository commands,
            PlayerService playerService, WorldEventLog eventLog, GameRules rules, Clock clock) {
        this.units = units;
        this.players = players;
        this.commands = commands;
        this.playerService = playerService;
        this.eventLog = eventLog;
        this.rules = rules;
        this.clock = clock;
    }

    /** Exército de quem acabou de entrar no mundo. */
    public void enlist(String worldId, String accountId) {
        rules.military().startingUnits().forEach((type, count) -> {
            ArmyUnit unit = new ArmyUnit(worldId, accountId, type);
            unit.add(count, 0);
            units.save(unit);
        });
    }

    @Transactional(readOnly = true)
    public ArmyView view(Player player, String worldId) {
        playerService.require(worldId);
        WorldPlayer me = players.findById(new WorldPlayerKey(worldId, player.id())).filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
        return view(me, OffsetDateTime.now(clock));
    }

    @Transactional
    public ArmyResult train(Player player, UUID commandId, String worldId, UnitType type, long amount,
            Target target) {
        String argument = "TREINAR:" + type + ":" + amount + ":" + target;
        Optional<ArmyResult> duplicate = duplicate(player, commandId, worldId, argument);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        positive(amount);
        WorldPlayer me = lock(player, worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        GameRulesFile.UnitRule rule = rules.military().units().get(type);
        int quartel = me.skillAt(Skill.QUARTEL, now);
        if (quartel < rule.quartelLevel()) {
            throw new WorldRuleException(WorldRuleException.Reason.UNIT_LOCKED,
                    "Esta unidade pede Quartel nível " + rule.quartelLevel());
        }
        Map<UnitType, ArmyUnit> army = army(worldId, player.id());
        requireRoom(me, army, target, amount, now);
        int discount = discountBp(me, now);
        long money = discounted(rule.money(), amount, discount);
        if (money > me.getMoney()) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_ENOUGH_MONEY,
                    "O treino custa R$ " + money + " e você tem R$ " + me.getMoney());
        }
        Map<Resource, Long> resources = new EnumMap<>(Resource.class);
        rule.resources().forEach((resource, perUnit) -> resources.put(resource,
                discounted(perUnit, amount, discount)));
        for (Map.Entry<Resource, Long> cost : resources.entrySet()) {
            if (cost.getValue() > me.stock(cost.getKey())) {
                throw new WorldRuleException(WorldRuleException.Reason.NOT_ENOUGH_RESOURCES,
                        "Faltam recursos no armazém: " + cost.getKey() + " " + cost.getValue() + " (você tem "
                                + me.stock(cost.getKey()) + ")");
            }
        }
        me.pay(money, MoneyMove.EXERCITO);
        resources.forEach(me::take);
        ArmyUnit unit = army.get(type);
        unit.add(target == Target.MAIN ? amount : 0, target == Target.RESERVE ? amount : 0);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.ARMY, worldId, argument, now));
        eventLog.record(worldId, WorldEvent.UNITS_TRAINED, player.id(), commandId, now, Map.of(
                "unit", type.name(), "amount", amount, "target", target.name(), "money", money));
        return new ArmyResult(commandId, WorldCommandResult.Status.APPLIED, view(me, now));
    }

    /** Dispensa unidades do exército principal; o que foi pago não volta. */
    @Transactional
    public ArmyResult dismiss(Player player, UUID commandId, String worldId, UnitType type, long amount) {
        String argument = "DISPENSAR:" + type + ":" + amount;
        Optional<ArmyResult> duplicate = duplicate(player, commandId, worldId, argument);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        positive(amount);
        WorldPlayer me = lock(player, worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        ArmyUnit unit = army(worldId, player.id()).get(type);
        if (unit.getMain() < amount) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_ENOUGH_UNITS,
                    "Você tem " + unit.getMain() + " no exército principal");
        }
        unit.add(-amount, 0);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.ARMY, worldId, argument, now));
        return new ArmyResult(commandId, WorldCommandResult.Status.APPLIED, view(me, now));
    }

    /** Move unidades entre o exército principal e a reserva, de graça, até a capacidade do destino. */
    @Transactional
    public ArmyResult move(Player player, UUID commandId, String worldId, UnitType type, long amount, Target to) {
        String argument = "MOVER:" + type + ":" + amount + ":" + to;
        Optional<ArmyResult> duplicate = duplicate(player, commandId, worldId, argument);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        positive(amount);
        WorldPlayer me = lock(player, worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        Map<UnitType, ArmyUnit> army = army(worldId, player.id());
        ArmyUnit unit = army.get(type);
        long available = to == Target.MAIN ? unit.getReserve() : unit.getMain();
        if (available < amount) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_ENOUGH_UNITS,
                    "Você tem " + available + (to == Target.MAIN ? " na reserva" : " no exército principal"));
        }
        requireRoom(me, army, to, amount, now);
        unit.add(to == Target.MAIN ? amount : -amount, to == Target.MAIN ? -amount : amount);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.ARMY, worldId, argument, now));
        return new ArmyResult(commandId, WorldCommandResult.Status.APPLIED, view(me, now));
    }

    /** Poder bruto do exército principal (Docs/01, seção 9.2). */
    public long power(String worldId, String accountId) {
        var table = rules.military().units();
        return units.findByWorldIdAndAccountId(worldId, accountId).stream()
                .mapToLong(u -> u.getMain() * table.get(u.getUnit()).power()).sum();
    }

    public long capacity(WorldPlayer me, OffsetDateTime now) {
        return rules.military().baseCapacity()
                + (long) me.skillAt(Skill.QUARTEL, now) * rules.skills().quartelCapacityPerLevel();
    }

    private ArmyView view(WorldPlayer me, OffsetDateTime now) {
        Map<UnitType, ArmyUnit> army = army(me.getWorldId(), me.getAccountId());
        int quartel = me.skillAt(Skill.QUARTEL, now);
        int discount = discountBp(me, now);
        long capacity = capacity(me, now);
        var table = rules.military().units();
        List<UnitView> list = java.util.Arrays.stream(UnitType.values()).map(type -> {
            GameRulesFile.UnitRule rule = table.get(type);
            Map<Resource, Long> resources = new EnumMap<>(Resource.class);
            rule.resources().forEach((r, perUnit) -> resources.put(r, discounted(perUnit, 1, discount)));
            ArmyUnit unit = army.get(type);
            return new UnitView(type, rule.power(), discounted(rule.money(), 1, discount), resources,
                    rule.quartelLevel(), quartel >= rule.quartelLevel(), unit.getMain(), unit.getReserve());
        }).toList();
        long main = list.stream().mapToLong(UnitView::main).sum();
        long reserve = list.stream().mapToLong(UnitView::reserve).sum();
        long power = list.stream().mapToLong(u -> u.main() * u.power()).sum();
        return new ArmyView(quartel, capacity, capacity / 2, main, reserve, power, discount, list);
    }

    /** Linhas do exército, criando as que faltam (zeradas). */
    private Map<UnitType, ArmyUnit> army(String worldId, String accountId) {
        Map<UnitType, ArmyUnit> army = new EnumMap<>(UnitType.class);
        units.findByWorldIdAndAccountId(worldId, accountId).forEach(u -> army.put(u.getUnit(), u));
        for (UnitType type : UnitType.values()) {
            army.computeIfAbsent(type, t -> units.save(new ArmyUnit(worldId, accountId, t)));
        }
        return army;
    }

    private void requireRoom(WorldPlayer me, Map<UnitType, ArmyUnit> army, Target target, long amount,
            OffsetDateTime now) {
        long capacity = capacity(me, now);
        long limit = target == Target.MAIN ? capacity : capacity / 2;
        long used = army.values().stream()
                .mapToLong(u -> target == Target.MAIN ? u.getMain() : u.getReserve()).sum();
        if (used + amount > limit) {
            throw new WorldRuleException(WorldRuleException.Reason.ARMY_FULL,
                    (target == Target.MAIN ? "O exército principal" : "A reserva") + " cabe " + limit
                            + " unidades e tem " + used);
        }
    }

    private int discountBp(WorldPlayer me, OffsetDateTime now) {
        return me.skillAt(Skill.SUPRIMENTO, now) * rules.skills().suprimentoUnitCostBp();
    }

    /** {@code perUnit × amount} com o desconto, arredondado para cima. */
    static long discounted(long perUnit, long amount, int discountBp) {
        long total = Math.multiplyExact(perUnit, amount);
        return Math.ceilDiv(Math.multiplyExact(total, 10_000L - discountBp), 10_000L);
    }

    private static void positive(long amount) {
        if (amount < 1 || amount > 100_000) {
            throw new InvalidCommandException("Comando inválido", Map.of("amount", "de 1 a 100000"));
        }
    }

    private WorldPlayer lock(Player player, String worldId) {
        playerService.require(worldId);
        return players.findByIdForUpdate(worldId, player.id()).filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
    }

    private Optional<ArmyResult> duplicate(Player player, UUID commandId, String worldId, String argument) {
        return commands.findById(commandId).map(previous -> {
            if (!previous.sameAction(player.id(), WorldCommand.ARMY, worldId, argument)) {
                throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
            }
            return new ArmyResult(commandId, WorldCommandResult.Status.DUPLICATE, view(player, worldId));
        });
    }
}
