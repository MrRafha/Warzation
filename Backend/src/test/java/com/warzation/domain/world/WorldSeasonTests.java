package com.warzation.domain.world;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

/** O mundo com e sem temporada (Fase A sem; Fase B com). */
class WorldSeasonTests {

    private static final OffsetDateTime T0 = OffsetDateTime.of(2026, 12, 6, 12, 0, 0, 0, ZoneOffset.UTC);

    @Test
    void withoutSeasonTheWorldNeverClosesAndCountsTheDaysApplied() {
        World world = new World("nordeste-teste", "Mundo", 300, null, T0, null, null, "jogador-1");
        assertThat(world.hasSeason()).isFalse();
        assertThat(world.acceptsPlayersAt(T0.plusYears(5))).isTrue();
        assertThat(world.dayAt(T0.plusDays(10))).isZero();

        world.scheduleNextDay(T0.plusDays(1));
        world.dayApplied(java.time.Duration.ofDays(1));
        world.dayApplied(java.time.Duration.ofDays(1));
        assertThat(world.dayAt(T0.plusDays(2))).isEqualTo(2);
    }

    @Test
    void withSeasonRegistrationClosesAndTheDayStopsAtTheEnd() {
        World world = new World("nordeste-teste", "Mundo", 300, 45, T0, T0.plusDays(15), T0.plusDays(45),
                "jogador-1");
        assertThat(world.hasSeason()).isTrue();
        assertThat(world.acceptsPlayersAt(T0.plusDays(14))).isTrue();
        assertThat(world.acceptsPlayersAt(T0.plusDays(15))).isFalse();
        assertThat(world.dayAt(T0.plusDays(3).plusHours(1))).isEqualTo(3);
        assertThat(world.dayAt(T0.plusDays(90))).isEqualTo(45);
    }
}
