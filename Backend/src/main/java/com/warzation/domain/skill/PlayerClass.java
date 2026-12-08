package com.warzation.domain.skill;

/**
 * Classe do jogador (Docs/01, seção 5.6, página Sınıf Sistemi). As três
 * primeiras são as do começo; a Rebelde só se escolhe depois da primeira.
 */
public enum PlayerClass {
    /** Askeriye: +50 em Técnicas de Guerra na primeira escolha; +20% de dano em toda guerra. */
    MILITAR(false),
    /** Kalemiye: +50 em Quartel na primeira escolha; +20% na fábrica de diamante e +10% na de recurso. */
    BUROCRACIA(false),
    /** İlmiye: +50 em Cientista e nível 5 na primeira escolha; −10% no tempo das habilidades. */
    ACADEMICO(false),
    /** İsyancı: sem bônus inicial; +30% de dano do lado rebelde e assinatura pela metade. */
    REBELDE(true);

    private final boolean unlockedAfterFirst;

    PlayerClass(boolean unlockedAfterFirst) {
        this.unlockedAfterFirst = unlockedAfterFirst;
    }

    /** Só se escolhe depois de já ter tido uma classe. */
    public boolean isUnlockedAfterFirst() {
        return unlockedAfterFirst;
    }
}
