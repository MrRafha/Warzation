package com.warzation.domain.press;

/** Cargos do jornal (Docs/01, seção 10). */
public enum NewspaperRole {
    /** Tudo. */
    DONO,
    /** Escolhe a manchete, retira artigo e cuida da equipe, menos o dono. */
    EDITOR_CHEFE,
    /** Escolhe a manchete e escreve em nome do jornal. */
    EDITOR,
    /** Publica coluna. */
    COLUNISTA,
    /** Publica notícia. */
    REPORTER;

    public boolean managesStaff() {
        return this == DONO || this == EDITOR_CHEFE;
    }

    /** Ordem do pagamento dos salários: o dono por último. */
    public int payOrder() {
        return this == DONO ? 99 : ordinal();
    }

    public boolean choosesHeadline() {
        return this == DONO || this == EDITOR_CHEFE || this == EDITOR;
    }
}
