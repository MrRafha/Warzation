package com.warzation.domain.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ProgressionTests {

    @Test
    void levelNeedsFiftyTimesTheLevel() {
        assertThat(Progression.xpToNext(1, 50)).isEqualTo(50);
        assertThat(Progression.xpToNext(4, 50)).isEqualTo(200);
    }

    @Test
    void gainingXpCanPassSeveralLevels() {
        assertThat(Progression.gain(1, 0, 40, 50)).isEqualTo(new Progression.Level(1, 40));
        assertThat(Progression.gain(1, 40, 20, 50)).isEqualTo(new Progression.Level(2, 10));
        // 50 + 100 + 150 = 300 para chegar ao nível 4
        assertThat(Progression.gain(1, 0, 320, 50)).isEqualTo(new Progression.Level(4, 20));
    }

    @Test
    void negativeXpIsRefused() {
        assertThatThrownBy(() -> Progression.gain(1, 0, -1, 50)).isInstanceOf(IllegalArgumentException.class);
    }
}
