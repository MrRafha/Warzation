package com.warzation.application.world;

/**
 * Fábrica como aparece no painel da província e em "minhas fábricas".
 * {@code resource} é nulo na fábrica de diamante, que rende dinheiro. Na
 * fábrica do Estado ({@code state}), {@code owner} é nulo e {@code slots} e
 * {@code upgradeDiamonds} são zero: não há limite de vagas nem como subir.
 */
public record FactoryView(
        String id,
        String type,
        String resource,
        PlayerView.Place province,
        PlayerView.Place owner,
        int level,
        Wage wage,
        long cash,
        int workers,
        int slots,
        int upgradeDiamonds,
        boolean state,
        /** Nome dado pelo dono, ou o automático ("Fábrica de couro em Teresina"). */
        String name,
        boolean named,
        /** XP juntada desde o último nível e a que falta para o próximo. */
        long xp,
        long upgradeXp,
        /** Versão do ícone (segundos); nulo sem ícone: a tela usa o do recurso. */
        Long iconVersion) {

    /** {@code mode} FIXED: reais por turno; PERCENT: porcentagem da produção para quem trabalha. */
    public record Wage(String mode, long value) {
    }
}
