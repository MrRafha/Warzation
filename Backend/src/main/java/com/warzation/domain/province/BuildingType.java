package com.warzation.domain.province;

/** Prédios de província e o índice que cada um alimenta (Docs/01, seção 7.1). */
public enum BuildingType {
    ESCOLA("EDUCACAO"),
    BASE_MILITAR("MILITAR"),
    ESTRADA("DESENVOLVIMENTO"),
    HOSPITAL("SAUDE");

    private final String index;

    BuildingType(String index) {
        this.index = index;
    }

    public String index() {
        return index;
    }
}
