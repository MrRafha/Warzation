package com.warzation.domain.economy;

/**
 * Fórmulas do turno de trabalho. Bônus em pontos-base (100 = 1%) para não
 * misturar ponto flutuante com dinheiro.
 */
public final class Production {

    private static final long BP = 10_000;

    private Production() {
    }

    /** Renda de um turno numa fábrica de diamante. */
    public static long diamondIncome(long perFactoryLevel, int factoryLevel, int playerLevel, int levelBonusBp,
            int scientist, int scientistIncomeBp) {
        double value = perFactoryLevel * factoryLevel
                * (1 + bonus(playerLevel - 1, levelBonusBp))
                * (1 + bonus(scientist, scientistIncomeBp));
        return Math.round(value);
    }

    /** Unidades de recurso de um turno, antes da cota da província. */
    public static long resourceUnits(long perFactoryLevel, int factoryLevel, int scientist, int scientistProductionBp) {
        return (long) Math.floor(perFactoryLevel * factoryLevel * (1 + bonus(scientist, scientistProductionBp)));
    }

    public static long warehouseCapacity(long base, int scientist, int scientistWarehouseBp) {
        return (long) Math.floor(base * (1 + bonus(scientist, scientistWarehouseBp)));
    }

    /** Parte do trabalhador no modo porcentagem; o resto fica com o dono. */
    public static long workerShare(long total, long percent) {
        return total * percent / 100;
    }

    private static double bonus(int levels, int bpPerLevel) {
        return Math.max(0, levels) * (double) bpPerLevel / BP;
    }
}
