package com.warzation.application.clock;

import com.warzation.application.rules.GameRules;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

/**
 * Dispara o {@link DayClock} periodicamente: a cada minuto, ou a cada dia do
 * mundo se ele for mais curto (GAME_SPEED alto). Desligado nos testes
 * automatizados, que avançam o tempo e chamam o relógio diretamente.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "application.clock.scheduler-enabled", havingValue = "true", matchIfMissing = true)
public class DayScheduler implements SchedulingConfigurer {

    static final Duration MAX_TICK = Duration.ofMinutes(1);
    private static final Logger log = LoggerFactory.getLogger(DayScheduler.class);

    private final DayClock days;
    private final GameRules rules;
    private final com.warzation.application.world.AuctionService auctions;
    private final com.warzation.application.world.MetricsService metrics;
    private final com.warzation.application.world.FactoryService factories;
    private final com.warzation.application.world.MoneyHistoryService money;

    public DayScheduler(DayClock days, GameRules rules, com.warzation.application.world.AuctionService auctions,
            com.warzation.application.world.MetricsService metrics,
            com.warzation.application.world.FactoryService factories,
            com.warzation.application.world.MoneyHistoryService money) {
        this.money = money;
        this.factories = factories;
        this.metrics = metrics;
        this.days = days;
        this.rules = rules;
        this.auctions = auctions;
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        Duration tick = tick(rules.dayDuration());
        log.info("Relógio do mundo verificando viradas do dia a cada {}", tick);
        registrar.addFixedDelayTask(this::run, tick);
    }

    static Duration tick(Duration day) {
        return day.compareTo(MAX_TICK) < 0 ? day : MAX_TICK;
    }

    private void run() {
        long applied = days.processDue();
        if (applied > 0) {
            log.debug("{} viradas do dia aplicadas", applied);
        }
        // Os leilões fecham em horários de relógio; o mesmo tique os resolve.
        auctions.processDue();
        // Primeira foto das métricas de cada mundo no dia UTC (painel do admin, Docs/06, seção 8).
        metrics.saveDue();
        // Histórico econômico (Docs/06, T4): guarda só os últimos 3 dias.
        money.pruneOld();
        // Trabalho automático na fábrica (Docs/06, T3): um turno por jogador vencido, cada um na sua transação.
        for (var key : factories.dueAutoWork()) {
            try {
                factories.autoTurn(key.worldId(), key.accountId());
            } catch (RuntimeException exception) {
                log.warn("Turno automático de {} no mundo {} falhou", key.accountId(), key.worldId(),
                        exception);
            }
        }
    }
}
