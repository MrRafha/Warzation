package com.warzation.application.clock;

import com.warzation.application.rules.GameRules;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldRepository;
import com.warzation.domain.world.WorldStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Relógio do servidor: aplica as viradas do dia vencidas de cada mundo em
 * andamento, com ou sem jogadores conectados.
 *
 * <p>O momento da próxima virada fica persistido no mundo, e cada mundo é
 * processado na própria transação com a linha bloqueada ({@code FOR UPDATE}).
 * Por isso dois processamentos simultâneos, no mesmo servidor ou em instâncias
 * diferentes, nunca aplicam o mesmo dia duas vezes, e um reinício retoma
 * exatamente de onde parou.
 *
 * <p>Depois de o servidor ficar desligado, recupera no máximo
 * {@code clock.maxCatchUpDays} viradas; as mais antigas são descartadas e
 * contadas em {@code days_skipped}.
 */
@Service
public class DayClock {

    static final Set<WorldStatus> TICKING = EnumSet.of(WorldStatus.OPEN, WorldStatus.RUNNING);
    private static final Logger log = LoggerFactory.getLogger(DayClock.class);

    private final WorldRepository worlds;
    private final GameRules rules;
    private final Clock clock;
    private final List<DayStep> steps;
    private final TransactionTemplate transaction;

    public DayClock(WorldRepository worlds, GameRules rules, Clock clock, ObjectProvider<DayStep> steps,
            PlatformTransactionManager transactionManager) {
        this.worlds = worlds;
        this.rules = rules;
        this.clock = clock;
        this.steps = steps.orderedStream().toList();
        this.transaction = new TransactionTemplate(transactionManager);
    }

    /** Processa todos os mundos com virada vencida. Devolve quantas viradas foram aplicadas. */
    public long processDue() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        long applied = 0;
        for (String worldId : worlds.findIdsWithDayDue(TICKING, now)) {
            try {
                applied += processWorld(worldId, now);
            } catch (RuntimeException exception) {
                // Um mundo com problema não pode travar a virada dos outros.
                log.error("Falha ao processar a virada do dia do mundo {}", worldId, exception);
            }
        }
        return applied;
    }

    /** Processa as viradas vencidas de um mundo até {@code now}. */
    public long processWorld(String worldId, OffsetDateTime now) {
        Long applied = transaction.execute(status -> {
            World world = worlds.findByIdForUpdate(worldId).orElse(null);
            if (world == null || !TICKING.contains(world.getStatus())) {
                return 0L;
            }
            Duration day = rules.dayDuration();
            if (world.getNextDayAt() == null) {
                // Mundo criado antes do relógio existir.
                world.scheduleNextDay(now.plus(day));
                return 0L;
            }
            long due = dueDays(world.getNextDayAt(), now, day);
            if (due == 0) {
                return 0L;
            }
            long limit = rules.clock().maxCatchUpDays();
            if (due > limit) {
                long skipped = due - limit;
                world.skipDays(skipped, day);
                log.warn("Mundo {}: {} viradas do dia além da recuperação máxima ({}) foram descartadas",
                        worldId, skipped, limit);
                due = limit;
            }
            for (long i = 0; i < due; i++) {
                OffsetDateTime at = world.getNextDayAt();
                long number = world.getDaysProcessed() + 1;
                for (DayStep step : steps) {
                    step.apply(world, number, at);
                }
                world.dayApplied(day);
            }
            return due;
        });
        return applied == null ? 0 : applied;
    }

    /** Quantas viradas venceram entre {@code next} (inclusive) e {@code now}. */
    static long dueDays(OffsetDateTime next, OffsetDateTime now, Duration day) {
        if (next.isAfter(now)) {
            return 0;
        }
        return Duration.between(next, now).toMillis() / day.toMillis() + 1;
    }
}
