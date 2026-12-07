package com.warzation.domain.politics;

/**
 * Formas de governo do Diplomacia (Docs/01, seção 8.1). Estado novo nasce
 * república; as outras vêm da lei Forma de governo (parte 6 da Etapa A2).
 */
public enum GovernmentForm {
    REPUBLICA,
    REPUBLICA_PARLAMENTARISTA,
    MONARQUIA_CONSTITUCIONAL,
    DITADURA;

    /** Governa um primeiro-ministro escolhido pelo parlamento; o chefe de Estado devolve leis em vez de vetar. */
    public boolean parliamentary() {
        return this == REPUBLICA_PARLAMENTARISTA || this == MONARQUIA_CONSTITUCIONAL;
    }
}
