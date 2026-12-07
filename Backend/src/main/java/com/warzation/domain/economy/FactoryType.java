package com.warzation.domain.economy;

/**
 * Fábricas do Diplomacia (Docs/01, seção 5.2). A de diamante rende dinheiro
 * (renda); as outras produzem um recurso, guardado no armazém.
 */
public enum FactoryType {
    DIAMANTE(null),
    COURO(Resource.COURO),
    TRM(Resource.TRM),
    PETROLEO(Resource.PETROLEO),
    OURO(Resource.OURO);

    private final Resource resource;

    FactoryType(Resource resource) {
        this.resource = resource;
    }

    /** Recurso produzido, ou {@code null} para a fábrica de diamante, que rende dinheiro. */
    public Resource resource() {
        return resource;
    }

    public boolean producesMoney() {
        return resource == null;
    }
}
