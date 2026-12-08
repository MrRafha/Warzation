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
     * Base do turno numa fábrica de diamante (Docs/01, seção 5.1):
     * {@code base × (1 + (nível − 1) × crescimento)}, com o nível travado em
     * {@code maxLevel} e arredondada para baixo. Diplomacia: 1.293, 3,9% e 200.
     */
    public static long diamondBase(long base, int growthBp, int maxLevel, int factoryLevel) {
        long level = Math.min(Math.max(1, factoryLevel), maxLevel);
        return base * (BP + (level - 1) * growthBp) / BP;
    }

    /**
     * Um turno numa fábrica de diamante, na ordem levantada no Diplomacia
     * (Docs/01, seção 5.1). Toda parcela é arredondada para baixo:
     * <ol>
     * <li>subtotal = base + bônus de nível + bônus do Cientista (somados sobre a base);</li>
     * <li>bruto = subtotal + bônus da região, aplicado a cada uma das três parcelas;</li>
     * <li>líquido = bruto − imposto + Desenvolvimento + Édito (sobre o bruto depois do imposto);</li>
     * <li>a divisão do salário acontece aqui; a classe vem por último, sobre a parte do jogador.</li>
     * </ol>
     */
    public record DiamondTurn(long base, long levelBonus, long scientistBonus, long subtotal, long provinceBonus,
            long gross, long tax, long developmentBonus, long edictBonus, long net, long classBonus, long total) {
    }

    /**
     * Parcelas do turno, com bônus em pontos-base. Região, imposto, Édito e
     * classe ainda não existem no jogo: quem chama passa zero. {@code total}
     * aplica a classe sobre o líquido inteiro (salário de 100%).
     */
    public static DiamondTurn diamondTurn(long base, int playerLevel, int levelBonusBp, int scientist,
            int scientistIncomeBp, long provinceBp, long taxBp, long developmentBp, long edictBp, long classBp) {
        long levelBonus = floorShare(base, bonusBp(playerLevel - 1, levelBonusBp));
        long scientistBonus = floorShare(base, bonusBp(scientist, scientistIncomeBp));
        long subtotal = base + levelBonus + scientistBonus;
        long region = Math.max(0, provinceBp);
        long provinceBonus = floorShare(base, region) + floorShare(levelBonus, region)
                + floorShare(scientistBonus, region);
        long gross = subtotal + provinceBonus;
        long tax = floorShare(gross, Math.max(0, taxBp));
        long afterTax = gross - tax;
        long developmentBonus = floorShare(afterTax, Math.max(0, developmentBp));
        long edictBonus = floorShare(afterTax, Math.max(0, edictBp));
        long net = afterTax + developmentBonus + edictBonus;
        long classBonus = floorShare(net, Math.max(0, classBp));
        return new DiamondTurn(base, levelBonus, scientistBonus, subtotal, provinceBonus, gross, tax,
                developmentBonus, edictBonus, net, classBonus, net + classBonus);
    }

    /** Bônus da classe sobre uma parte já dividida, arredondado para baixo. */
    public static long classBonus(long share, long classBp) {
        return floorShare(share, Math.max(0, classBp));
    }

    /** {@code value × bp / 10.000}, arredondado para baixo. */
    private static long floorShare(long value, long bp) {
        return value * bp / BP;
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

    /** XP base do turno: (base + nível da fábrica × porNível) × percent / 100, arredondado (Seviye Sistemi). */
    public static int baseWorkXp(int base, int perFactoryLevel, int factoryLevel, int percent) {
        long raw = (long) (base + (long) perFactoryLevel * Math.max(1, factoryLevel)) * percent;
        return (int) ((raw + 50) / 100);
    }

    /** XP de um turno com o bônus do Suprimento e Instrução. */
    public static int workXp(int base, int supply, int supplyXpBp) {
        return workXp(base, supply, supplyXpBp, 0);
    }

    /** XP do turno com um bônus a mais, em pontos-base (Sede de formação do partido), somado ao do Suprimento. */
    public static int workXp(int base, int supply, int supplyXpBp, long extraBp) {
        return (int) (base * (BP + bonusBp(supply, supplyXpBp) + extraBp) / BP);
    }

    /** Parte do trabalhador no modo porcentagem; o resto fica com o dono. */
    public static long workerShare(long total, long percent) {
        return total * percent / 100;
    }

    private static long bonusBp(int levels, int bpPerLevel) {
        return (long) Math.max(0, levels) * bpPerLevel;
    }
}
