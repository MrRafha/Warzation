package com.warzation.domain.world;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class EnergyTests {

    private static final OffsetDateTime T0 = OffsetDateTime.of(2026, 12, 6, 12, 0, 0, 0, ZoneOffset.UTC);
    private static final Duration TICK = Duration.ofMinutes(6);

    @Test
    void regeneratesOnlyWholeTicksAndKeepsThePartialTime() {
        Energy.State state = Energy.regenerate(0, T0, T0.plusMinutes(13), 100, 5, TICK);
        assertThat(state.hp()).isEqualTo(10);
        assertThat(state.since()).isEqualTo(T0.plusMinutes(12));

        Energy.State later = Energy.regenerate(state.hp(), state.since(), T0.plusMinutes(18), 100, 5, TICK);
        assertThat(later.hp()).isEqualTo(15);
    }

    @Test
    void neverPassesTheMaximum() {
        Energy.State state = Energy.regenerate(98, T0, T0.plusHours(5), 100, 5, TICK);
        assertThat(state.hp()).isEqualTo(100);
        assertThat(state.since()).isEqualTo(T0.plusHours(5));
    }

    @Test
    void readingTwiceGivesTheSameValue() {
        Energy.State once = Energy.regenerate(40, T0, T0.plusMinutes(30), 100, 5, TICK);
        Energy.State settledThenRead = Energy.regenerate(once.hp(), once.since(), T0.plusMinutes(30), 100, 5, TICK);
        assertThat(settledThenRead).isEqualTo(once);
    }

    @Test
    void clockGoingBackDoesNotChangeTheValue() {
        Energy.State state = Energy.regenerate(40, T0, T0.minusMinutes(30), 100, 5, TICK);
        assertThat(state.hp()).isEqualTo(40);
    }

    @Test
    void fullAtCountsTheMissingTicks() {
        assertThat(Energy.fullAt(new Energy.State(90, T0), 100, 5, TICK)).isEqualTo(T0.plusMinutes(12));
        assertThat(Energy.fullAt(new Energy.State(91, T0), 100, 5, TICK)).isEqualTo(T0.plusMinutes(12));
        assertThat(Energy.fullAt(new Energy.State(0, T0), 100, 5, TICK)).isEqualTo(T0.plusMinutes(120));
        assertThat(Energy.fullAt(new Energy.State(100, T0), 100, 5, TICK)).isNull();
    }
}
