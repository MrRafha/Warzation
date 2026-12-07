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
        return diamondIncome(perFactoryLevel, factoryLevel, playerLevel, levelBonusBp, scientist, scientistIncomeBp, 0);
    }

    /**
     * Renda com o bônus do índice de Desenvolvimento da província da fábrica
     * ({@code developmentBp}), que multiplica por cima dos outros.
     */
    public static long diamondIncome(long perFactoryLevel, int factoryLevel, int playerLevel, int levelBonusBp,
            int scientist, int scientistIncomeBp, long developmentBp) {
        java.math.BigInteger numerator = java.math.BigInteger.valueOf(perFactoryLevel * factoryLevel)
                .multiply(java.math.BigInteger.valueOf(BP + bonusBp(playerLevel - 1, levelBonusBp)))
                .multiply(java.math.BigInteger.valueOf(BP + bonusBp(scientist, scientistIncomeBp)))
                .multiply(java.math.BigInteger.valueOf(BP + Math.max(0, developmentBp)));
        java.math.BigInteger denominator = java.math.BigInteger.valueOf(BP * BP * BP);
        return numerator.add(denominator.shiftRight(1)).divide(denominator).longValueExact();
    }

    /** Unidades de recurso de um turno, antes da cota da província. */
    public static long resourceUnits(long perFactoryLevel, int factoryLevel, int scientist, int scientistProductionBp) {
        return resourceUnits(perFactoryLevel, factoryLevel, scientist, scientistProductionBp, 0);
    }

    /** Unidades com o bônus do índice de Desenvolvimento, que multiplica por cima do Cientista. */
    public static long resourceUnits(long perFactoryLevel, int factoryLevel, int scientist, int scientistProductionBp,
            long developmentBp) {
        return perFactoryLevel * factoryLevel * (BP + bonusBp(scientist, scientistProductionBp))
                * (BP + Math.max(0, developmentBp)) / (BP * BP);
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
