package com.warzation.domain.economy;

/**
 * Fórmulas do turno de trabalho. Bônus em pontos-base (100 = 1%) e conta
 * inteira, para não haver erro de arredondamento com dinheiro.
 */
public final class Production {

    private static final long BP = 10_000;

    private Production() {
    }

    /**
     * Um turno numa fábrica de diamante, na ordem levantada no Diplomacia
     * (Docs/01, seção 5.1). Cada parcela é arredondada ao real mais próximo:
     * <ol>
     * <li>subtotal = base + bônus de nível + bônus do Cientista (somados sobre a base);</li>
     * <li>bruto = subtotal + bônus da província (sobre o subtotal);</li>
     * <li>líquido = bruto − imposto + Desenvolvimento + Édito (os dois sobre o
     * bruto depois do imposto) + bônus fixo de classe.</li>
     * </ol>
     */
    public record DiamondTurn(long base, long levelBonus, long scientistBonus, long subtotal, long provinceBonus,
            long gross, long tax, long developmentBonus, long edictBonus, long classBonus, long net) {
    }

    /**
     * Parcelas do turno. Bônus em pontos-base. Província, imposto, Édito e
     * classe ainda não existem no jogo: quem chama passa zero.
     */
    public static DiamondTurn diamondTurn(long base, int playerLevel, int levelBonusBp, int scientist,
            int scientistIncomeBp, long provinceBp, long taxBp, long developmentBp, long edictBp, long classFixed) {
        long levelBonus = share(base, bonusBp(playerLevel - 1, levelBonusBp));
        long scientistBonus = share(base, bonusBp(scientist, scientistIncomeBp));
        long subtotal = base + levelBonus + scientistBonus;
        long provinceBonus = share(subtotal, Math.max(0, provinceBp));
        long gross = subtotal + provinceBonus;
        long tax = share(gross, Math.max(0, taxBp));
        long afterTax = gross - tax;
        long developmentBonus = share(afterTax, Math.max(0, developmentBp));
        long edictBonus = share(afterTax, Math.max(0, edictBp));
        long classBonus = Math.max(0, classFixed);
        return new DiamondTurn(base, levelBonus, scientistBonus, subtotal, provinceBonus, gross, tax,
                developmentBonus, edictBonus, classBonus, afterTax + developmentBonus + edictBonus + classBonus);
    }

    /** Renda líquida de um turno, só com os bônus que já existem no jogo. */
    public static long diamondIncome(long perFactoryLevel, int factoryLevel, int playerLevel, int levelBonusBp,
            int scientist, int scientistIncomeBp) {
        return diamondIncome(perFactoryLevel, factoryLevel, playerLevel, levelBonusBp, scientist, scientistIncomeBp, 0);
    }

    /** Renda líquida com o bônus do índice de Desenvolvimento da província da fábrica. */
    public static long diamondIncome(long perFactoryLevel, int factoryLevel, int playerLevel, int levelBonusBp,
            int scientist, int scientistIncomeBp, long developmentBp) {
        return diamondTurn(perFactoryLevel * factoryLevel, playerLevel, levelBonusBp, scientist, scientistIncomeBp,
                0, 0, developmentBp, 0, 0).net();
    }

    /** {@code value × bp / 10.000}, arredondado ao inteiro mais próximo. */
    private static long share(long value, long bp) {
        return (value * bp + BP / 2) / BP;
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
