package com.warzation.application.clock;

import static com.warzation.application.clock.ClockTestSupport.T0;
import static org.assertj.core.api.Assertions.assertThat;

import com.warzation.WarzationApplication;
import com.warzation.application.clock.ClockTestSupport.AppliedDay;
import com.warzation.application.clock.ClockTestSupport.MutableClock;
import com.warzation.application.clock.ClockTestSupport.RecordingStep;
import com.warzation.application.player.Player;
import com.warzation.application.world.WorldService;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldRepository;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/** Reiniciar o servidor não repete nem pula viradas do dia: a agenda está no banco. */
class DayClockRestartTests {

    private static final Player ONE = new Player("jogador-1", "Jogador 1");

    @TempDir
    Path databaseDirectory;

    @Test
    void restartResumesExactlyWhereItStopped() {
        String jdbcUrl = "jdbc:h2:file:" + databaseDirectory.resolve("warzation").toAbsolutePath() + ";MODE=PostgreSQL";
        String worldId;

        try (ConfigurableApplicationContext run = start(jdbcUrl, T0)) {
            worldId = run.getBean(WorldService.class).create(ONE, UUID.randomUUID(), "nordeste-teste", "Reinício")
                    .world().id();
            run.getBean(MutableClock.class).set(T0.plus(Duration.ofHours(60)));
            assertThat(run.getBean(DayClock.class).processDue()).isEqualTo(2);
        }

        // Volta no mesmo instante: nada a repetir.
        try (ConfigurableApplicationContext run = start(jdbcUrl, T0.plus(Duration.ofHours(60)))) {
            assertThat(run.getBean(DayClock.class).processDue()).isZero();

            run.getBean(MutableClock.class).set(T0.plus(Duration.ofDays(3)));
            assertThat(run.getBean(DayClock.class).processDue()).isEqualTo(1);
            assertThat(run.getBean(RecordingStep.class).appliedTo(worldId))
                    .containsExactly(new AppliedDay(worldId, 3, T0.plus(Duration.ofDays(3))));
        }

        // Volta depois de 2 dias desligado: recupera as 2 viradas perdidas, sem pular.
        try (ConfigurableApplicationContext run = start(jdbcUrl, T0.plus(Duration.ofDays(5)))) {
            assertThat(run.getBean(DayClock.class).processDue()).isEqualTo(2);
            assertThat(run.getBean(RecordingStep.class).appliedTo(worldId)).extracting(AppliedDay::day)
                    .containsExactly(4L, 5L);
            World world = run.getBean(WorldRepository.class).findById(worldId).orElseThrow();
            assertThat(world.getDaysProcessed()).isEqualTo(5);
            assertThat(world.getDaysSkipped()).isZero();
        }
    }

    private static ConfigurableApplicationContext start(String jdbcUrl, Instant now) {
        ConfigurableApplicationContext context = new SpringApplicationBuilder(
                WarzationApplication.class, ClockTestSupport.class)
                .profiles("test")
                .run("--spring.datasource.url=" + jdbcUrl, "--server.port=0", "--spring.main.banner-mode=off");
        context.getBean(MutableClock.class).set(now);
        return context;
    }
}
