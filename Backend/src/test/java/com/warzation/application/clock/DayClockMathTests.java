package com.warzation.application.clock;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

class DayClockMathTests {

    private static final OffsetDateTime NEXT = OffsetDateTime.parse("2026-12-07T12:00:00Z");
    private static final Duration DAY = Duration.ofDays(1);

    @Test
    void nothingIsDueBeforeTheNextDay() {
        assertThat(DayClock.dueDays(NEXT, NEXT.minusSeconds(1), DAY)).isZero();
    }

    @Test
    void theDayTurnsExactlyAtItsTime() {
        assertThat(DayClock.dueDays(NEXT, NEXT, DAY)).isEqualTo(1);
    }

    @Test
    void countsEveryDayThatAlreadyExpired() {
        assertThat(DayClock.dueDays(NEXT, NEXT.plusHours(23), DAY)).isEqualTo(1);
        assertThat(DayClock.dueDays(NEXT, NEXT.plusDays(2), DAY)).isEqualTo(3);
    }

    @Test
    void schedulerTicksEveryMinuteOrEveryDayIfShorter() {
        assertThat(DayScheduler.tick(DAY)).isEqualTo(Duration.ofMinutes(1));
        assertThat(DayScheduler.tick(Duration.ofSeconds(1))).isEqualTo(Duration.ofSeconds(1));
    }
}
