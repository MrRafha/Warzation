package com.warzation.domain.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class ProgressionTests {

    private static final Progression WIKI = new Progression(250, List.of(new Progression.Band(80, 1.085),
            new Progression.Band(90, 1.30), new Progression.Band(null, 1.40)));

    @Test
    void curveMatchesTheWikiTable() {
        // Página Seviye Sistemi: XP total para chegar a cada nível.
        assertThat(WIKI.totalTo(2)).isEqualTo(250);
        assertThat(WIKI.totalTo(5)).isEqualTo(1_134);
        assertThat(WIKI.totalTo(10)).isEqualTo(3_184);
        assertThat(WIKI.totalTo(15)).isEqualTo(6_268);
        assertThat(WIKI.totalTo(20)).isEqualTo(10_907);
        assertThat(WIKI.totalTo(30)).isEqualTo(28_377);
        assertThat(WIKI.totalTo(40)).isEqualTo(67_880);
        assertThat(WIKI.totalTo(50)).isEqualTo(157_203);
        assertThat(WIKI.totalTo(80)).isEqualTo(1_848_291);
        assertThat(WIKI.totalTo(90)).isEqualTo(8_554_767);
        assertThat(WIKI.totalTo(100)).isEqualTo(160_001_266);
    }

    @Test
    void gainCarriesOverAndSkipsLevels() {
        assertThat(WIKI.gain(1, 0, 240)).isEqualTo(new Progression.Level(1, 240));
        assertThat(WIKI.gain(1, 240, 20)).isEqualTo(new Progression.Level(2, 10));
        // 250 + 271 = 521 até o nível 3.
        assertThat(WIKI.gain(1, 0, 530)).isEqualTo(new Progression.Level(3, 9));
    }

    @Test
    void negativeXpIsRejected() {
        assertThatThrownBy(() -> WIKI.gain(1, 0, -1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void veryHighLevelsDoNotOverflow() {
        assertThat(WIKI.xpToNext(500)).isPositive();
        assertThat(WIKI.gain(1, 0, Long.MAX_VALUE / 8).level()).isGreaterThan(100);
    }
}
