package com.warzation.domain.economy;

/**
 * Fórmulas do turno de trabalho. Bônus em pontos-base (100 = 1%) e conta
 * inteira, para não haver erro de arredondamento com dinheiro.
 */
public final class Production {

    private static final long BP = 10_000;

    private Production() {
    }

    /** Renda de um turno numa fábrica de diamante, arredondada ao real mais próximo. */
    public static long diamondIncome(long perFactoryLevel, int factoryLevel, int playerLevel, int levelBonusBp,
            int scientist, int scientistIncomeBp) {
        long numerator = perFactoryLevel * factoryLevel
                * (BP + bonusBp(playerLevel - 1, levelBonusBp))
                * (BP + bonusBp(scientist, scientistIncomeBp));
        long denominator = BP * BP;
        return (numerator + denominator / 2) / denominator;
    }

    /** Unidades de recurso de um turno, antes da cota da província. */
    public static long resourceUnits(long perFactoryLevel, int factoryLevel, int scientist, int scientistProductionBp) {
        return perFactoryLevel * factoryLevel * (BP + bonusBp(scientist, scientistProductionBp)) / BP;
    }

    /** Armazém: base × (1 + Cientista × bônus + pontos de Armazém Grande × bônus). */
    public static long warehouseCapacity(long base, int scientist, int scientistWarehouseBp, int bigWarehousePoints,
            int bigWarehouseBp) {
        return base * (BP + bonusBp(scientist, scientistWarehouseBp) + bonusBp(bigWarehousePoints, bigWarehouseBp))
                / BP;
    }

    /** XP de um turno com o bônus do Suprimento e Instrução. */
    public static int workXp(int base, int supply, int supplyXpBp) {
        return (int) (base * (BP + bonusBp(supply, supplyXpBp)) / BP);
    }

    /** Parte do trabalhador no modo porcentagem; o resto fica com o dono. */
    public static long workerShare(long total, long percent) {
        return total * percent / 100;
    }

    private static long bonusBp(int levels, int bpPerLevel) {
        return (long) Math.max(0, levels) * bpPerLevel;
    }
}
