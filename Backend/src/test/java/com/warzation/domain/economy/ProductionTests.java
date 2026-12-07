package com.warzation.domain.economy;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ProductionTests {

    @Test
    void diamondIncomeApproximatesTheTurnObservedInDiplomacia() {
        // Levantado: fábrica de diamante nível 141, jogador nível 41 (+30%),
        // Cientista 93 (+0,25% por nível) rendeu R$ 20.467 por turno. Com os
        // valores provisórios (R$ 90 por nível de fábrica, +0,75% por nível do
        // jogador) o resultado fica a menos de 1% disso.
        long income = Production.diamondIncome(90, 141, 41, 75, 93, 25);
        assertThat(income).isEqualTo(20_333);
        assertThat(Math.abs(income - 20_467) / 20_467.0).isLessThan(0.01);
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
