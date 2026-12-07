package com.warzation.application.map;

import java.util.List;

/**
 * Formato de {@code data/scenarios/<id>/scenario.json}, versão 2. Documentado em
 * {@code Backend/data/README.md}. Campos desconhecidos são rejeitados na leitura.
 */
public record ScenarioFile(
        int formatVersion,
        String id,
        String name,
        boolean provisional,
        String geometryFile,
        List<State> states,
        List<Terrain> terrains,
        List<Province> provinces,
        List<List<String>> connections) {

    /** Estado do cenário; vira um país em cada mundo. A capital é onde o jogador começa. */
    public record State(String id, String name, String capital) {
    }

    public record Terrain(String id, String name, String description) {
    }

    public record Province(
            String id,
            String name,
            String state,
            MainCity mainCity,
            String terrain,
            Boolean coastal,
            List<Deposit> deposits,
            /**
             * Bônus da região por tipo de fábrica, em porcentagem (3 a 20, como
             * no Diplomacia). Os valores do Nordeste vêm de dados reais
             * (Backend/data/scenarios/nordeste-teste/BONUS_DA_REGIAO.md).
             */
            java.util.Map<com.warzation.domain.economy.FactoryType, Integer> factoryBonus) {

        /** Bônus da região em pontos-base; zero se o cenário não define. */
        public int factoryBonusBp(com.warzation.domain.economy.FactoryType type) {
            Integer percent = factoryBonus == null ? null : factoryBonus.get(type);
            return percent == null ? 0 : percent * 100;
        }
    }

    public record MainCity(String name, Double lon, Double lat) {
    }

    public record Deposit(Resource resource, Abundance abundance) {
    }

    public enum Resource {
        PEDRA,
        METAL,
        PETROLEO
    }

    public enum Abundance {
        BAIXA,
        MEDIA,
        ALTA
    }
}
