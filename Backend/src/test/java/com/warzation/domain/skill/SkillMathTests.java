package com.warzation.domain.skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

class SkillMathTests {

    @Test
    void costGrowsLinearly() {
        assertThat(SkillMath.cost(500, 2)).isEqualTo(1_000);
        assertThat(SkillMath.cost(500, 100)).isEqualTo(50_000);
    }

    @Test
    void doublingTheLevelMultipliesTheTimeByAboutFivePointSeven() {
        // Curva levantada no Diplomacia: dobrar o nível multiplica o tempo por ~5,7.
        for (int level : new int[] {10, 50, 100, 400}) {
            double ratio = (double) SkillMath.seconds(12, 2511, 2 * level) / SkillMath.seconds(12, 2511, level);
            assertThat(ratio).isCloseTo(5.7, within(0.01));
        }
    }

    @Test
    void academicCareerReducesTheTime() {
        // Índice de Educação 10 × 2% = −20%.
        assertThat(SkillMath.reduced(1_000, 2_000)).isEqualTo(800);
        assertThat(SkillMath.reduced(1_000, 20_000)).isZero();
    }
}
