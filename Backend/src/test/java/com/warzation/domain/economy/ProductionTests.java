package com.warzation.domain.economy;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ProductionTests {

    @Test
    void diamondBaseGrowsWithTheFactoryLevelUpToTwoHundred() {
        // Levantado em Buenos Aires: base 1.293 × (1 + (nível − 1) × 3,9%), para baixo.
        assertThat(Production.diamondBase(1_293, 390, 200, 1)).isEqualTo(1_293);
        assertThat(Production.diamondBase(1_293, 390, 200, 26)).isEqualTo(2_553);
        assertThat(Production.diamondBase(1_293, 390, 200, 141)).isEqualTo(8_352);
        assertThat(Production.diamondBase(1_293, 390, 200, 250))
                .isEqualTo(Production.diamondBase(1_293, 390, 200, 200));
    }

    @Test
    void diamondTurnReproducesTheTurnObservedInDiplomacia() {
        // Portão da A1 (Docs/01, seção 5.1): jogador nível 50, fábrica nível 141,
        // Cientista 100, região +19%, Desenvolvimento 6% (índice 2), Édito 6%,
        // classe Burocracia +20%, salário de 100%. O jogo mostra R$ 21.602.
        long base = Production.diamondBase(1_293, 390, 200, 141);
        Production.DiamondTurn turn = Production.diamondTurn(base, 50, 75, 100, 25, 1_900, 0, 600, 600, 2_000);
        assertThat(turn.levelBonus()).isEqualTo(3_069);
        assertThat(turn.scientistBonus()).isEqualTo(2_088);
        assertThat(turn.subtotal()).isEqualTo(13_509);
        // A região vale parcela por parcela: 1.586 + 583 + 396.
        assertThat(turn.provinceBonus()).isEqualTo(2_565);
        assertThat(turn.gross()).isEqualTo(16_074);
        assertThat(turn.developmentBonus()).isEqualTo(964);
        assertThat(turn.edictBonus()).isEqualTo(964);
        assertThat(turn.classBonus()).isEqualTo(3_600);
        assertThat(turn.total()).isEqualTo(21_602);
    }

    @Test
    void levelAndScientistAddUpOnTheBaseInsteadOfMultiplying() {
        // +30% de nível e +25% de Cientista dão +55%, não 1,30 × 1,25 = +62,5%.
        assertThat(Production.diamondTurn(1_000, 41, 75, 100, 25, 0, 0, 0, 0, 0).total()).isEqualTo(1_550);
    }

    @Test
    void newPlayerAtANewFactoryEarnsTheBase() {
        assertThat(Production.diamondTurn(1_293, 1, 75, 0, 25, 0, 0, 0, 0, 0).total()).isEqualTo(1_293);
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
        assertThat(Production.diamondTurn(90, 1, 0, 0, 0, 0, 0, 4_000, 0, 0).total()).isEqualTo(126);
        assertThat(Production.resourceUnits(10, 1, 0, 0, 3_000)).isEqualTo(13);
        assertThat(Production.resourceUnits(10, 1, 100, 50, 3_000)).isEqualTo(19);
    }

    @Test
    void supplyAddsXpPerTurn() {
        assertThat(Production.workXp(20, 1, 25)).isEqualTo(20);
        // Seviye Sistemi: (50 + nível da fábrica × 5) × 0,3, arredondado.
        assertThat(Production.baseWorkXp(50, 5, 1, 30)).isEqualTo(17);
        assertThat(Production.baseWorkXp(50, 5, 3, 30)).isEqualTo(20);
        assertThat(Production.baseWorkXp(50, 5, 100, 30)).isEqualTo(165);
        assertThat(Production.workXp(20, 100, 25)).isEqualTo(25);
    }
}
