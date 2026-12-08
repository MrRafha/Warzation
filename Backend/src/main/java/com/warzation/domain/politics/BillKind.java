package com.warzation.domain.politics;

/**
 * Tipos de projeto já implementados (Docs/01, seção 8.5). Os demais da
 * tabela entram com os sistemas deles (guerra, fronteiras, imprensa,
 * transferências, monarquia e ditadura).
 */
public enum BillKind {
    /** Proposta genérica, sem efeito automático. */
    LEI_GENERICA(Majority.SIMPLES, true, true),
    /** Taxa de imposto de um tipo de fábrica, ou de todos, de 0% a 100%. */
    IMPOSTO(Majority.SIMPLES, true, true),
    /** Gasto simbólico; não tira dinheiro do tesouro. */
    ORCAMENTO(Majority.SIMPLES, true, true),
    /** 50, 100, 150 ou 200 cadeiras, a partir da próxima eleição. */
    TAMANHO_PARLAMENTO(Majority.SIMPLES, true, true),
    /** Novo nome do Estado, de 3 a 50 caracteres e único. */
    NOME_DO_ESTADO(Majority.SIMPLES, false, false),
    /**
     * Troca a forma de governo. Para a monarquia, maioria absoluta com 70% e o
     * candidato a monarca na proposta ({@link #majorityFor}).
     */
    FORMA_DE_GOVERNO(Majority.ABSOLUTA, false, false),
    /** Troca o primeiro-ministro pelo nome escrito na proposta. */
    MOCAO_DE_CENSURA(Majority.ABSOLUTA, false, false),
    /** O monarca indica um herdeiro; aprovado, ocupa o primeiro posto vago. */
    APROVACAO_DE_HERDEIRO(Majority.ABSOLUTA, false, false),
    /**
     * O chefe de Estado da república vira ditador: o parlamento é dissolvido,
     * as outras leis caem e as eleições param.
     */
    DECLARACAO_DE_DITADURA(Majority.ABSOLUTA_80, false, false),
    /** Só o ditador propõe; passa na hora e abre a eleição. */
    DECLARACAO_DE_REPUBLICA(Majority.SIMPLES, false, false),
    /** Entrega uma província (não a capital) a outro país; params "provincia:paisQueRecebe". */
    TRANSFERENCIA_DE_PROVINCIA(Majority.ABSOLUTA, false, false),
    /**
     * Aberta sozinha no país que recebe, depois da transferência passar no que
     * entrega; params "provincia:paisQueEntrega". Maioria simples com o voto do
     * chefe do governo, em 1 hora.
     */
    APROVACAO_DE_TRANSFERENCIA(Majority.SIMPLES, false, false),
    /** A província (não a capital nem a última) vira um país novo; params "provincia". */
    INDEPENDENCIA_DE_PROVINCIA(Majority.ABSOLUTA_70, false, false),
    /** Abre ou fecha as fronteiras; params "FECHADAS" ou "ABERTAS" (Docs/01, seção 8.8). */
    POLITICA_DE_FRONTEIRAS(Majority.SIMPLES, true, true),
    /**
     * Declara guerra de conquista de uma província própria contra uma vizinha;
     * params "provinciaAtacante:provinciaAlvo". O sim ou não do chefe do
     * governo ou do Ministro das Relações Exteriores decide na hora.
     */
    AUTORIZACAO_DE_GUERRA(Majority.SIMPLES, false, false),
    /** Liga ou desliga a censura de imprensa; params "ATIVA" ou "INATIVA" (Docs/01, seção 10). */
    CENSURA_DE_IMPRENSA(Majority.SIMPLES, true, true);

    private final Majority majority;
    private final boolean vetoable;
    private final boolean returnable;

    BillKind(Majority majority, boolean vetoable, boolean returnable) {
        this.majority = majority;
        this.vetoable = vetoable;
        this.returnable = returnable;
    }

    public Majority majority() {
        return majority;
    }

    /** A maioria de um projeto deste tipo com estes parâmetros. */
    public Majority majorityFor(String params) {
        if (this == FORMA_DE_GOVERNO && params != null
                && params.startsWith(GovernmentForm.MONARQUIA_CONSTITUCIONAL.name())) {
            return Majority.ABSOLUTA_70;
        }
        return majority;
    }

    /** O chefe de Estado da república pode vetar. */
    public boolean vetoable() {
        return vetoable;
    }

    /** No parlamentarismo e na monarquia, o chefe de Estado pode devolver ao parlamento uma vez. */
    public boolean returnable() {
        return returnable;
    }
}
