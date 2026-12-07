package com.warzation.application.world;

import java.util.List;
import java.util.Map;

/** Painel de uma província do mundo. */
public record ProvinceView(
        String id,
        String name,
        String countryId,
        String countryName,
        String terrain,
        boolean coastal,
        List<Deposit> deposits,
        int playersHere,
        List<Building> buildings,
        Treasury treasury,
        /** Bônus da região por tipo de fábrica, em %. */
        Map<String, Integer> factoryBonus) {

    /**
     * Prédios de um tipo: quantidade, índice ("0" a "10" ou "10+") e preço do
     * próximo prédio, que sobe a cada faixa de 25.
     */
    public record Building(String type, String index, int count, long nextMoney, Map<String, Long> nextResources) {
    }

    /** Tesouro da província: paga os prédios. */
    public record Treasury(long money, long couro, long trm, long petroleo, long ouro) {
    }

    public record Deposit(String resource, String abundance) {
    }
}
