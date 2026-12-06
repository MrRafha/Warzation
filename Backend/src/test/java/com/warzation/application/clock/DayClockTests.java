package com.warzation.application.clock;

import static com.warzation.application.clock.ClockTestSupport.T0;
import static org.assertj.core.api.Assertions.assertThat;

import com.warzation.application.clock.ClockTestSupport.AppliedDay;
import com.warzation.application.clock.ClockTestSupport.MutableClock;
import com.warzation.application.clock.ClockTestSupport.RecordingStep;
import com.warzation.application.player.Player;
import com.warzation.application.world.WorldService;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldRepository;
import com.warzation.domain.world.WorldStatus;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/** A virada do dia é aplicada uma única vez por dia, sem depender de clientes conectados. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:day-clock;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000")
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class DayClockTests {

    private static final Player ONE = new Player("jogador-1", "Jogador 1");

    @Autowired
    private WorldService worldService;

    @Autowired
    private WorldRepository worlds;

    @Autowired
    private DayClock days;

    @Autowired
    private MutableClock clock;

    @Autowired
    private RecordingStep recorded;

    @BeforeEach
    void resetClock() {
        clock.set(T0);
    }

    @Test
    void daysTurnWithNoClientConnected() {
        String worldId = newWorld();

        clock.advance(Duration.ofHours(23));
        days.processDue();
        assertThat(recorded.appliedTo(worldId)).isEmpty();

        clock.advance(Duration.ofHours(1));
        days.processDue();
        assertThat(recorded.appliedTo(worldId)).containsExactly(new AppliedDay(worldId, 1, T0.plus(Duration.ofDays(1))));

        clock.advance(Duration.ofDays(2).plusHours(5));
        days.processDue();
        assertThat(recorded.appliedTo(worldId)).extracting(AppliedDay::day).containsExactly(1L, 2L, 3L);
        assertThat(recorded.appliedTo(worldId)).extracting(AppliedDay::at).containsExactly(
                T0.plus(Duration.ofDays(1)), T0.plus(Duration.ofDays(2)), T0.plus(Duration.ofDays(3)));

        World world = worlds.findById(worldId).orElseThrow();
        assertThat(world.getDaysProcessed()).isEqualTo(3);
        assertThat(world.getDaysSkipped()).isZero();
        assertThat(world.getNextDayAt().toInstant()).isEqualTo(T0.plus(Duration.ofDays(4)));
        assertThat(worldService.get(worldId).day()).isEqualTo(3);
        assertThat(worldService.get(worldId).clock().daysProcessed()).isEqualTo(3);
    }

    @Test
    void processingAgainAtTheSameMomentAppliesNothing() {
        String worldId = newWorld();
        clock.advance(Duration.ofDays(2));

        assertThat(days.processWorld(worldId, clock.offsetNow())).isEqualTo(2);
        assertThat(days.processWorld(worldId, clock.offsetNow())).isZero();
        assertThat(recorded.appliedTo(worldId)).hasSize(2);
    }

    @Test
    void recoversAtMostTheConfiguredNumberOfDaysAfterDowntime() {
        String worldId = newWorld();

        clock.advance(Duration.ofDays(5));
        assertThat(days.processWorld(worldId, clock.offsetNow())).isEqualTo(3);

        // Os 2 dias mais antigos foram descartados; os 3 recentes mantêm seus números e horários.
        assertThat(recorded.appliedTo(worldId)).extracting(AppliedDay::day).containsExactly(3L, 4L, 5L);
        assertThat(recorded.appliedTo(worldId).get(0).at()).isEqualTo(T0.plus(Duration.ofDays(3)));

        World world = worlds.findById(worldId).orElseThrow();
        assertThat(world.getDaysProcessed()).isEqualTo(5);
        assertThat(world.getDaysSkipped()).isEqualTo(2);
        assertThat(world.getNextDayAt().toInstant()).isEqualTo(T0.plus(Duration.ofDays(6)));
    }

    @Test
    void concurrentProcessingNeverAppliesTheSameDayTwice() throws Exception {
        String worldId = newWorld();
        clock.advance(Duration.ofDays(3));

        ExecutorService pool = Executors.newFixedThreadPool(4);
        CountDownLatch go = new CountDownLatch(1);
        Callable<Long> attempt = () -> {
            go.await();
            return days.processWorld(worldId, clock.offsetNow());
        };
        try {
            List<Future<Long>> results = List.of(pool.submit(attempt), pool.submit(attempt),
                    pool.submit(attempt), pool.submit(attempt));
            go.countDown();
            long total = 0;
            for (Future<Long> result : results) {
                total += result.get();
            }
            assertThat(total).isEqualTo(3);
        } finally {
            pool.shutdownNow();
        }
        assertThat(recorded.appliedTo(worldId)).extracting(AppliedDay::day).containsExactly(1L, 2L, 3L);
    }

    @Test
    void finishedWorldsDoNotTurnTheDay() {
        String worldId = newWorld();
        World world = worlds.findById(worldId).orElseThrow();
        world.changeStatus(WorldStatus.FINISHED);
        worlds.save(world);

        clock.advance(Duration.ofDays(2));
        days.processDue();

        assertThat(recorded.appliedTo(worldId)).isEmpty();
    }

    private String newWorld() {
        String worldId = worldService.create(ONE, UUID.randomUUID(), "nordeste-teste", null).world().id();
        assertThat(worldService.get(worldId).opensAt().toInstant()).isEqualTo(T0);
        return worldId;
    }
}
