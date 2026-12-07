package com.warzation.domain.politics;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Regras de aprovação do parlamento (Docs/01, seção 8.5). */
class MajorityTests {

    @Test
    void simpleMajorityNeedsMoreYesThanNoAndAtLeastOneVote() {
        assertThat(Majority.SIMPLES.approves(1, 0, 50)).isTrue();
        assertThat(Majority.SIMPLES.approves(3, 3, 50)).isFalse();
        assertThat(Majority.SIMPLES.approves(0, 0, 50)).isFalse();
    }

    @Test
    void absoluteMajorityNeedsMoreThanHalfOfWhoCanVote() {
        // Exemplo da wiki: 20 eleitores, 9 a favor e ninguém contra → rejeitada (precisa de 11).
        assertThat(Majority.ABSOLUTA.approves(9, 0, 20)).isFalse();
        assertThat(Majority.ABSOLUTA.approves(10, 0, 20)).isFalse();
        assertThat(Majority.ABSOLUTA.approves(11, 0, 20)).isTrue();
    }

    @Test
    void qualifiedMajoritiesAlsoNeedTheirShareOfVotesCast() {
        // Absoluta + 70%: 15 sim e 6 não de 20 → 71% dos votos dados.
        assertThat(Majority.ABSOLUTA_70.approves(15, 6, 20)).isTrue();
        // 11 sim e 5 não → 68,75%: não basta.
        assertThat(Majority.ABSOLUTA_70.approves(11, 5, 20)).isFalse();
        // Absoluta + 80%: 16 sim e 4 não → exatamente 80%.
        assertThat(Majority.ABSOLUTA_80.approves(16, 4, 20)).isTrue();
        assertThat(Majority.ABSOLUTA_80.approves(15, 4, 20)).isFalse();
    }
}
