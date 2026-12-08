package com.warzation.application.world;

import com.warzation.application.CommandConflictException;
import com.warzation.application.InvalidCommandException;
import com.warzation.application.player.Player;
import com.warzation.application.rules.GameRules;
import com.warzation.application.rules.GameRulesFile;
import com.warzation.domain.skill.Passive;
import com.warzation.domain.skill.PlayerClass;
import com.warzation.domain.skill.Skill;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldCommand;
import com.warzation.domain.world.WorldCommandRepository;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Habilidades e passivas (Docs/01, seção 6). Uma habilidade sobe por vez; o
 * custo é pago na hora e o nível sobe no horário salvo, aplicado na próxima
 * leitura ou ação, mesmo que o servidor tenha ficado desligado no meio.
 */
@Service
public class SkillService {

    private final WorldPlayerRepository players;
    private final WorldCommandRepository commands;
    private final WorldEventLog eventLog;
    private final PlayerService playerService;
    private final GameRules rules;
    private final Clock clock;

    public SkillService(
            WorldPlayerRepository players,
            WorldCommandRepository commands,
            WorldEventLog eventLog,
            PlayerService playerService,
            GameRules rules,
            Clock clock) {
        this.players = players;
        this.commands = commands;
        this.eventLog = eventLog;
        this.playerService = playerService;
        this.rules = rules;
        this.clock = clock;
    }

    /** Começa a subir {@code skill} um nível, pagando o custo agora. */
    @Transactional
    public PlayerCommandResult upgrade(Player player, UUID commandId, String worldId, Skill skill) {
        Optional<PlayerCommandResult> duplicate = duplicate(player, commandId, WorldCommand.UPGRADE_SKILL, worldId,
                skill.name());
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        WorldPlayer me = lockActive(player, worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        playerService.settle(me, now);

        if (me.isUpgradingAt(now)) {
            throw new WorldRuleException(WorldRuleException.Reason.ALREADY_UPGRADING,
                    "Já há uma habilidade subindo (" + me.getUpgradeSkill() + "), até " + me.getUpgradeEndsAt());
        }
        int target = me.skill(skill) + 1;
        if (target > rules.skills().maxLevel()) {
            throw new WorldRuleException(WorldRuleException.Reason.MAX_LEVEL,
                    skill + " já está no nível máximo");
        }
        long cost = playerService.upgradeCost(target);
        if (me.getMoney() < cost) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_ENOUGH_MONEY,
                    "Subir " + skill + " ao nível " + target + " custa R$ " + cost + " e você tem R$ " + me.getMoney());
        }
        OffsetDateTime endsAt = now.plus(playerService.upgradeDuration(me, target));
        me.startUpgrade(skill, endsAt, cost);

        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.UPGRADE_SKILL, worldId, skill.name(),
                now));
        eventLog.record(worldId, WorldEvent.SKILL_UPGRADE_STARTED, player.id(), commandId, now, Map.of(
                "skill", skill.name(), "toLevel", target, "cost", cost, "endsAt", endsAt.toString()));
        return new PlayerCommandResult(commandId, WorldCommandResult.Status.APPLIED,
                playerService.view(world, player, me, now));
    }

    /**
     * Distribui os pontos passivos (1 por nível do jogador). Pode trocar a
     * distribuição quando quiser: resetar é grátis.
     */
    @Transactional
    public PlayerCommandResult setPassives(Player player, UUID commandId, String worldId,
            Map<Passive, Integer> values) {
        String argument = values.get(Passive.PROPAGANDA) + ":" + values.get(Passive.IMPOSTOS) + ":"
                + values.get(Passive.VOO_RAPIDO) + ":" + values.get(Passive.ARMAZEM_GRANDE);
        Optional<PlayerCommandResult> duplicate = duplicate(player, commandId, WorldCommand.SET_PASSIVES, worldId,
                argument);
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        WorldPlayer me = lockActive(player, worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        playerService.settle(me, now);

        GameRulesFile.Skills skills = rules.skills();
        Map<String, String> problems = new LinkedHashMap<>();
        int total = 0;
        for (Passive passive : Passive.values()) {
            int value = values.get(passive);
            int max = skills.passiveMax().get(passive);
            if (value < 0 || value > max) {
                problems.put(fieldOf(passive), "de 0 a " + max);
            }
            total += value;
        }
        if (!problems.isEmpty()) {
            throw new InvalidCommandException("Comando inválido", problems);
        }
        if (total > me.getLevel()) {
            throw new WorldRuleException(WorldRuleException.Reason.NOT_ENOUGH_PASSIVE_POINTS,
                    "Você tem " + me.getLevel() + " ponto(s) passivo(s) e distribuiu " + total);
        }
        me.setPassives(values.get(Passive.PROPAGANDA), values.get(Passive.IMPOSTOS),
                values.get(Passive.VOO_RAPIDO), values.get(Passive.ARMAZEM_GRANDE));

        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.SET_PASSIVES, worldId, argument, now));
        Map<String, Object> data = new LinkedHashMap<>();
        values.forEach((passive, value) -> data.put(passive.name(), value));
        eventLog.record(worldId, WorldEvent.PASSIVES_SET, player.id(), commandId, now, data);
        return new PlayerCommandResult(commandId, WorldCommandResult.Status.APPLIED,
                playerService.view(world, player, me, now));
    }

    /**
     * Escolhe ou troca a classe (Docs/01, seção 5.6). A Rebelde só depois da
     * primeira; cada escolha trava a troca por 7 dias; os bônus iniciais
     * vêm só na primeira escolha.
     */
    @Transactional
    public PlayerCommandResult chooseClass(Player player, UUID commandId, String worldId, PlayerClass value) {
        Optional<PlayerCommandResult> duplicate = duplicate(player, commandId, WorldCommand.CHOOSE_CLASS, worldId,
                value.name());
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        World world = playerService.require(worldId);
        WorldPlayer me = lockActive(player, worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        playerService.settle(me, now);

        GameRulesFile.Classes classes = rules.classes();
        PlayerClass before = me.getPlayerClass();
        if (before == value) {
            throw new WorldRuleException(WorldRuleException.Reason.CLASS_NOT_AVAILABLE,
                    "Você já é da classe " + value);
        }
        if (before == null && value.isUnlockedAfterFirst()) {
            throw new WorldRuleException(WorldRuleException.Reason.CLASS_NOT_AVAILABLE,
                    "A classe " + value + " só se escolhe depois da primeira classe");
        }
        OffsetDateTime unlocksAt = playerService.classUnlocksAt(me);
        if (unlocksAt != null && now.isBefore(unlocksAt)) {
            throw new WorldRuleException(WorldRuleException.Reason.CLASS_LOCKED,
                    "A troca de classe fica travada até " + unlocksAt);
        }
        me.chooseClass(value, now, classes.startSkillPoints(), rules.skills().maxLevel(),
                classes.academicStartLevel());

        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.CHOOSE_CLASS, worldId, value.name(),
                now));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("playerClass", value.name());
        data.put("first", before == null);
        if (before != null) {
            data.put("previous", before.name());
        }
        eventLog.record(worldId, WorldEvent.CLASS_CHOSEN, player.id(), commandId, now, data);
        return new PlayerCommandResult(commandId, WorldCommandResult.Status.APPLIED,
                playerService.view(world, player, me, now));
    }

    /** Nome do campo da requisição de cada passiva, para os erros de validação. */
    public static String fieldOf(Passive passive) {
        return switch (passive) {
            case PROPAGANDA -> "propaganda";
            case IMPOSTOS -> "impostos";
            case VOO_RAPIDO -> "vooRapido";
            case ARMAZEM_GRANDE -> "armazemGrande";
        };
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
        World world = playerService.require(worldId);
        WorldPlayer me = players.findById(new WorldPlayerKey(worldId, player.id())).orElseThrow();
        return Optional.of(new PlayerCommandResult(commandId, WorldCommandResult.Status.DUPLICATE,
                playerService.view(world, player, me, OffsetDateTime.now(clock))));
    }

    private WorldPlayer lockActive(Player player, String worldId) {
        return players.findByIdForUpdate(worldId, player.id())
                .filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
    }
}
