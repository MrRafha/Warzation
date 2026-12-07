package com.warzation.domain.province;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BuildingMathTests {

    @Test
    void priceRisesTenPercentEveryTwentyFiveBuildings() {
        assertThat(BuildingMath.priceOf(100_000, 1, 10, 25)).isEqualTo(100_000);
        assertThat(BuildingMath.priceOf(100_000, 25, 10, 25)).isEqualTo(100_000);
        assertThat(BuildingMath.priceOf(100_000, 26, 10, 25)).isEqualTo(110_000);
        // Exemplo da wiki: a 101ª escola custa R$ 140 mil, 616 ouro, 560 couro e 420 TRM.
        assertThat(BuildingMath.priceOf(100_000, 101, 10, 25)).isEqualTo(140_000);
        assertThat(BuildingMath.priceOf(440, 101, 10, 25)).isEqualTo(616);
        assertThat(BuildingMath.priceOf(400, 101, 10, 25)).isEqualTo(560);
        assertThat(BuildingMath.priceOf(300, 101, 10, 25)).isEqualTo(420);
    }

    @Test
    void totalCrossesTheStep() {
        // Do 24º ao 27º: dois a preço cheio e dois a +10%.
        assertThat(BuildingMath.total(100, 23, 4, 10, 25)).isEqualTo(100 + 100 + 110 + 110);
    }
}
