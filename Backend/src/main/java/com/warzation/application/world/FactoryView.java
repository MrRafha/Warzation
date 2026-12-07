package com.warzation.application.world;

/**
 * Fábrica como aparece no painel da província e em "minhas fábricas".
 * {@code resource} é nulo na fábrica de diamante, que rende dinheiro.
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
        int upgradeDiamonds) {

    /** {@code mode} FIXED: reais por turno; PERCENT: porcentagem da produção para quem trabalha. */
    public record Wage(String mode, long value) {
    }
}
