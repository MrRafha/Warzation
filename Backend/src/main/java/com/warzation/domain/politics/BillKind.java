package com.warzation.domain.politics;

/**
 * Tipos de projeto já implementados (Docs/01, seção 8.5). Os demais da
 * tabela entram com os sistemas deles (guerra, fronteiras, imprensa,
 * transferências, formas de governo).
 */
public enum BillKind {
    /** Proposta genérica, sem efeito automático. */
    LEI_GENERICA(Majority.SIMPLES, true),
    /** Taxa de imposto de um tipo de fábrica, ou de todos, de 0% a 100%. */
    IMPOSTO(Majority.SIMPLES, true),
    /** Gasto simbólico; não tira dinheiro do tesouro. */
    ORCAMENTO(Majority.SIMPLES, true),
    /** 50, 100, 150 ou 200 cadeiras, a partir da próxima eleição. */
    TAMANHO_PARLAMENTO(Majority.SIMPLES, true),
    /** Novo nome do Estado, de 3 a 50 caracteres e único. */
    NOME_DO_ESTADO(Majority.SIMPLES, false);

    private final Majority majority;
    private final boolean vetoable;

    BillKind(Majority majority, boolean vetoable) {
        this.majority = majority;
        this.vetoable = vetoable;
    }

    public Majority majority() {
        return majority;
    }

    public boolean vetoable() {
        return vetoable;
    }
}
