package com.warzation.domain.economy;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ProductionTests {

    @Test
    void diamondTurnReproducesTheBreakdownObservedInDiplomacia() {
        // Turno real (Docs/01, seção 5.1): base R$ 8.352, bônus de nível de
        // 36,75% (jogador nível 50 a 0,75% por nível), Cientista 100,
        // província +19%, Desenvolvimento 6% (índice 2), Édito 6% e classe
        // Escriba +R$ 3.600. Líquido observado: R$ 21.602.
        Production.DiamondTurn turn = Production.diamondTurn(8_352, 50, 75, 100, 25, 1_900, 0, 600, 600, 3_600);
        assertThat(turn.levelBonus()).isEqualTo(3_069);
        assertThat(turn.scientistBonus()).isEqualTo(2_088);
        assertThat(turn.subtotal()).isEqualTo(13_509);
        // O jogo mostra R$ 2.565 e bruto R$ 16.074; 19% de 13.509 dá 2.567.
        // A diferença de R$ 2 é o arredondamento do "19%" exibido.
        assertThat(turn.gross()).isCloseTo(16_074, org.assertj.core.data.Offset.offset(2L));

        // Do bruto observado em diante, a conta fecha no real.
        Production.DiamondTurn fromGross = Production.diamondTurn(16_074, 1, 0, 0, 0, 0, 0, 600, 600, 3_600);
        assertThat(fromGross.developmentBonus()).isEqualTo(964);
        assertThat(fromGross.edictBonus()).isEqualTo(964);
        assertThat(fromGross.net()).isEqualTo(21_602);
    }

    @Test
    void levelAndScientistAddUpOnTheBaseInsteadOfMultiplying() {
        // +30% de nível e +25% de Cientista dão +55%, não 1,30 × 1,25 = +62,5%.
        assertThat(Production.diamondIncome(100, 1, 41, 75, 100, 25)).isEqualTo(155);
    }

    @Test
    void newPlayerAtANewFactoryEarnsTheBase() {
        assertThat(Production.diamondIncome(90, 1, 1, 75, 0, 25)).isEqualTo(90);
        assertThat(Production.diamondIncome(90, 2, 1, 75, 0, 25)).isEqualTo(180);
    }

    @Test
    void resourceUnitsGrowWithFactoryLevelAndScientist() {
        assertThat(Production.resourceUnits(10, 1, 0, 50)).isEqualTo(10);
        assertThat(Production.resourceUnits(10, 3, 100, 50)).isEqualTo(45);
    }

    @Test
    void workerShareRoundsDownInFavourOfTheOwner() {
        assertThat(Production.workerShare(10, 50)).isEqualTo(5);
        assertThat(Production.workerShare(9, 50)).isEqualTo(4);
        assertThat(Production.workerShare(90, 100)).isEqualTo(90);
        assertThat(Production.workerShare(90, 0)).isZero();
    }

    @Test
    void warehouseGrowsWithScientist() {
        assertThat(Production.warehouseCapacity(90_000, 0, 50, 0, 100)).isEqualTo(90_000);
        assertThat(Production.warehouseCapacity(90_000, 100, 50, 0, 100)).isEqualTo(135_000);
        // Armazém Grande: +1% por ponto, somado ao bônus do Cientista.
        assertThat(Production.warehouseCapacity(90_000, 100, 50, 25, 100)).isEqualTo(157_500);
    }

    @Test
    void developmentMultipliesOnTopOfTheOtherBonuses() {
        // Desenvolvimento 10+: +40% na renda de diamante e +30% nos recursos.
        assertThat(Production.diamondIncome(90, 1, 1, 0, 0, 0, 4_000)).isEqualTo(126);
        assertThat(Production.resourceUnits(10, 1, 0, 0, 3_000)).isEqualTo(13);
        assertThat(Production.resourceUnits(10, 1, 100, 50, 3_000)).isEqualTo(19);
    }

    @Test
    void supplyAddsXpPerTurn() {
        assertThat(Production.workXp(20, 1, 25)).isEqualTo(20);
        assertThat(Production.workXp(20, 100, 25)).isEqualTo(25);
    }
}
