package com.warzation.application.world;

import com.warzation.domain.world.MoneyMove;
import com.warzation.application.CommandConflictException;
import com.warzation.application.InvalidCommandException;
import com.warzation.application.player.Player;
import com.warzation.application.rules.GameRules;
import com.warzation.application.rules.GameRulesFile;
import com.warzation.domain.military.WarParticipantRepository;
import com.warzation.domain.press.ArticleRepository;
import com.warzation.domain.press.ArticleVoteRepository;
import com.warzation.domain.world.DailyTaskClaim;
import com.warzation.domain.world.DailyTaskClaimRepository;
import com.warzation.domain.world.WorldCommand;
import com.warzation.domain.world.WorldCommandRepository;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldEventRepository;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerRepository;
import com.warzation.domain.world.XpGain;
import com.warzation.domain.world.XpGainRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Missões diárias, tarefas de início e histórico de XP (Docs/01, seção 13).
 *
 * <p>Missões diárias: zeram às 00:00 UTC; o progresso vem do que o jogador fez
 * no dia (turnos de trabalho, golpe numa guerra de verdade, curtidas em
 * autores diferentes) e o prêmio se resgata no mesmo dia.
 *
 * <p>Tarefas de início: 6 em ordem, pagas assim que feitas, sem XP. A de
 * operação militar e a de partido contam o que o jogador já tem; as outras
 * pedem a ação depois de a tarefa abrir. O pagamento sai quando o jogador
 * abre as missões (a tela inicial consulta sempre).
 */
@Service
public class TaskService {

    public record Daily(String key, String kind, int goal, long progress, long money, int xp, int diamonds,
            int minLevel, boolean done, boolean claimed,
            /** Por que não dá para resgatar; nulo se dá ou já foi. */
            String problem) {
    }

    public record Starter(int step, int total, String key, long money, int diamonds,
            /** Telas já vistas, na tarefa de explorar. */
            Set<String> explored) {
    }

    public record XpEntry(String source, long amount, OffsetDateTime at) {
    }

    public record TasksView(List<Daily> daily, OffsetDateTime resetsAt,
            /** Tarefa de início atual; nula depois das 6. */
            Starter starter,
            /** Tarefas de início pagas nesta consulta, para a tela parabenizar. */
            List<String> starterJustDone, long xp24h, List<XpEntry> xpHistory) {
    }

    public record TaskResult(WorldCommandResult.Status status, TasksView tasks) {
    }

    /** Telas da tarefa de explorar: mapa, parlamento e eleições. */
    public static final Set<String> EXPLORE_PAGES = Set.of("MAPA", "PARLAMENTO", "ELEICOES");

    private final DailyTaskClaimRepository claims;
    private final XpGainRepository gains;
    private final WorldEventRepository events;
    private final WarParticipantRepository participants;
    private final ArticleRepository articles;
    private final ArticleVoteRepository votes;
    private final WorldPlayerRepository players;
    private final WorldCommandRepository commands;
    private final WorldEventLog eventLog;
    private final PlayerService playerService;
    private final XpLog xpLog;
    private final GameRules rules;
    private final Clock clock;

    public TaskService(DailyTaskClaimRepository claims, XpGainRepository gains, WorldEventRepository events,
            WarParticipantRepository participants, ArticleRepository articles, ArticleVoteRepository votes,
            WorldPlayerRepository players, WorldCommandRepository commands, WorldEventLog eventLog,
            PlayerService playerService, XpLog xpLog, GameRules rules, Clock clock) {
        this.claims = claims;
        this.gains = gains;
        this.events = events;
        this.participants = participants;
        this.articles = articles;
        this.votes = votes;
        this.players = players;
        this.commands = commands;
        this.eventLog = eventLog;
        this.playerService = playerService;
        this.xpLog = xpLog;
        this.rules = rules;
        this.clock = clock;
    }

    /** Missões do dia; paga antes as tarefas de início já feitas. */
    @Transactional
    public TasksView view(Player player, String worldId) {
        playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldPlayer me = lock(worldId, player.id(), now);
        List<String> done = advanceStarter(me, now);
        return view(me, now, done);
    }

    /** Resgata o prêmio de uma missão concluída hoje. */
    @Transactional
    public TaskResult claim(Player player, UUID commandId, String worldId, String key) {
        GameRulesFile.DailyTask task = rules.player().dailyTasks().stream().filter(t -> t.key().equals(key))
                .findFirst().orElseThrow(() -> new InvalidCommandException("Comando inválido",
                        Map.of("key", "missão desconhecida")));
        OffsetDateTime now = OffsetDateTime.now(clock);
        String argument = today(now) + ":" + key;
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isPresent()) {
            if (!previous.get().sameAction(player.id(), WorldCommand.DAILY_TASK, worldId, argument)) {
                throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
            }
            WorldPlayer me = players.findById(new com.warzation.domain.world.WorldPlayerKey(worldId, player.id()))
                    .orElseThrow(PlayerService::notInWorld);
            return new TaskResult(WorldCommandResult.Status.DUPLICATE, view(me, now, List.of()));
        }
        playerService.require(worldId);
        WorldPlayer me = lock(worldId, player.id(), now);
        LocalDate day = today(now);
        if (claims.existsById(new DailyTaskClaim.Key(worldId, player.id(), day, key))) {
            throw refused("O prêmio desta missão já foi resgatado hoje");
        }
        Daily daily = daily(me, task, day, Set.of(), now);
        if (daily.problem() != null) {
            throw refused(daily.problem());
        }
        claims.save(new DailyTaskClaim(worldId, player.id(), day, key, now));
        me.earn(task.money(), MoneyMove.MISSAO);
        me.addDiamonds(task.diamonds());
        xpLog.gain(me, "MISSAO", task.xp(), now);
        eventLog.record(worldId, WorldEvent.DAILY_TASK_CLAIMED, player.id(), commandId, now,
                Map.of("task", key, "money", task.money(), "xp", task.xp(), "diamonds", task.diamonds()));
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.DAILY_TASK, worldId, argument, now));
        claims.flush();
        return new TaskResult(WorldCommandResult.Status.APPLIED, view(me, now, List.of()));
    }

    /** Marca uma tela vista na tarefa de explorar; fora dela, não faz nada. */
    @Transactional
    public TasksView explore(Player player, String worldId, String page) {
        if (page == null || !EXPLORE_PAGES.contains(page)) {
            throw new InvalidCommandException("Comando inválido", Map.of("page", "uma destas: " + EXPLORE_PAGES));
        }
        playerService.require(worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        WorldPlayer me = lock(worldId, player.id(), now);
        if (currentStarter(me) != null && currentStarter(me).key().equals("EXPLORAR")) {
            me.explored(page);
        }
        List<String> done = advanceStarter(me, now);
        return view(me, now, done);
    }

    // ------------------------------------------------------------------- apoio

    private TasksView view(WorldPlayer me, OffsetDateTime now, List<String> starterDone) {
        LocalDate day = today(now);
        Set<String> claimed = claims.findByWorldIdAndAccountIdAndDay(me.getWorldId(), me.getAccountId(), day)
                .stream().map(DailyTaskClaim::getTaskKey).collect(Collectors.toSet());
        List<Daily> daily = rules.player().dailyTasks().stream().map(t -> daily(me, t, day, claimed, now))
                .toList();
        GameRulesFile.StarterTask current = currentStarter(me);
        Starter starter = current == null ? null : new Starter(me.getStarterStep() + 1,
                rules.player().starterTasks().size(), current.key(), current.money(), current.diamonds(),
                me.getStarterExplored());
        List<XpGain> history = gains.findByWorldIdAndAccountIdAndGainedAtGreaterThanEqualOrderByGainedAtDesc(
                me.getWorldId(), me.getAccountId(), now.minusHours(rules.player().xpHistoryHours()));
        return new TasksView(daily, day.plusDays(1).atStartOfDay().atOffset(ZoneOffset.UTC), starter, starterDone,
                history.stream().mapToLong(XpGain::getAmount).sum(),
                history.stream().map(g -> new XpEntry(g.getSource(), g.getAmount(), g.getGainedAt())).toList());
    }

    private Daily daily(WorldPlayer me, GameRulesFile.DailyTask task, LocalDate day, Set<String> claimed,
            OffsetDateTime now) {
        OffsetDateTime since = day.atStartOfDay().atOffset(ZoneOffset.UTC);
        long progress = switch (task.kind()) {
            case "TRABALHO" -> events.countByWorldIdAndAccountIdAndEventTypeAndOccurredAtGreaterThanEqual(
                    me.getWorldId(), me.getAccountId(), WorldEvent.WORKED, since);
            case "GUERRA" -> Math.min(1, participants.countRealWarHitsSince(me.getWorldId(), me.getAccountId(),
                    since));
            default -> votes.countLikedAuthorsSince(me.getWorldId(), me.getAccountId(), since,
                    rules.press().prizeMinChars());
        };
        progress = Math.min(progress, task.goal());
        boolean done = progress >= task.goal();
        boolean isClaimed = claimed.contains(task.key());
        String problem = null;
        if (!isClaimed) {
            if (me.getLevel() < task.minLevel()) {
                problem = "missão para nível " + task.minLevel() + " ou mais";
            } else if (!done) {
                problem = "missão ainda não concluída";
            }
        }
        return new Daily(task.key(), task.kind(), task.goal(), progress, task.money(), task.xp(), task.diamonds(),
                task.minLevel(), done, isClaimed, problem);
    }

    /** Paga as tarefas de início feitas, em ordem; devolve as pagas agora. */
    private List<String> advanceStarter(WorldPlayer me, OffsetDateTime now) {
        List<String> done = new ArrayList<>();
        GameRulesFile.StarterTask task;
        while ((task = currentStarter(me)) != null && starterDone(me, task.key(), now)) {
            me.earn(task.money(), MoneyMove.MISSAO);
            me.addDiamonds(task.diamonds());
            eventLog.record(me.getWorldId(), WorldEvent.STARTER_TASK_DONE, me.getAccountId(), null, now,
                    Map.of("task", task.key(), "money", task.money(), "diamonds", task.diamonds()));
            me.starterDone(now);
            done.add(task.key());
        }
        return done;
    }

    private boolean starterDone(WorldPlayer me, String key, OffsetDateTime now) {
        String worldId = me.getWorldId();
        String accountId = me.getAccountId();
        OffsetDateTime since = me.getStarterStepAt() == null ? OffsetDateTime.parse("2000-01-01T00:00:00Z")
                : me.getStarterStepAt();
        return switch (key) {
            case "TRABALHAR" -> events.countByWorldIdAndAccountIdAndEventTypeAndOccurredAtGreaterThanEqual(worldId,
                    accountId, WorldEvent.WORKED, since) > 0;
            case "OPERACAO" -> me.getAutoWarId() != null && me.getAutoUntil() != null
                    && now.isBefore(me.getAutoUntil());
            case "PARTIDO" -> me.getPartyId() != null;
            case "EXPLORAR" -> me.getStarterExplored().containsAll(EXPLORE_PAGES);
            case "ARTIGO" -> articles.existsByWorldIdAndAuthorAccountIdAndCreatedAtGreaterThanEqual(worldId,
                    accountId, since);
            case "HABILIDADE" -> events.countByWorldIdAndAccountIdAndEventTypeAndOccurredAtGreaterThanEqual(
                    worldId, accountId, WorldEvent.SKILL_UPGRADE_STARTED, since) > 0;
            default -> false;
        };
    }

    private GameRulesFile.StarterTask currentStarter(WorldPlayer me) {
        List<GameRulesFile.StarterTask> tasks = rules.player().starterTasks();
        return me.getStarterStep() < tasks.size() ? tasks.get(me.getStarterStep()) : null;
    }

    private static LocalDate today(OffsetDateTime now) {
        return now.withOffsetSameInstant(ZoneOffset.UTC).toLocalDate();
    }

    private WorldPlayer lock(String worldId, String accountId, OffsetDateTime now) {
        WorldPlayer me = players.findByIdForUpdate(worldId, accountId).filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
        playerService.settle(me, now);
        return me;
    }

    private static WorldRuleException refused(String message) {
        return new WorldRuleException(WorldRuleException.Reason.TASK_NOT_ALLOWED, message);
    }
}
