package com.warzation.domain.world;

/**
 * Insígnias (Docs/01, seção 13.2, página Rozetler & Başarımlar). Saem
 * sozinhas quando a condição é cumprida, nunca se perdem e são só
 * prestígio. {@code goal} é o número da condição (nível, fábricas,
 * trabalhos, saldo, nível da fábrica ou vitórias); zero quando não há.
 */
public enum Badge {
    PRIMEIRO_PASSO(Category.SOCIAL, Kind.ENTRAR, 0),
    CIDADAO(Category.SOCIAL, Kind.CIDADANIA, 0),
    TENENTE(Category.SOCIAL, Kind.NIVEL, 5),
    MAJOR(Category.SOCIAL, Kind.NIVEL, 10),
    CORONEL(Category.SOCIAL, Kind.NIVEL, 20),
    IMPERADOR(Category.SOCIAL, Kind.NIVEL, 50),
    EMPREENDEDOR(Category.ECONOMIA, Kind.FABRICAS, 1),
    GIGANTE_INDUSTRIAL(Category.ECONOMIA, Kind.FABRICAS, 5),
    OPERARIO(Category.ECONOMIA, Kind.TRABALHOS, 1),
    TRABALHADOR(Category.ECONOMIA, Kind.TRABALHOS, 10),
    MAQUINA_DE_PRODUCAO(Category.ECONOMIA, Kind.TRABALHOS, 100),
    RICO(Category.ECONOMIA, Kind.SALDO, 1_000_000),
    BILIONARIO(Category.ECONOMIA, Kind.SALDO, 1_000_000_000),
    MESTRE_DE_FABRICA(Category.ECONOMIA, Kind.NIVEL_DA_FABRICA, 10),
    LENDA_INDUSTRIAL(Category.ECONOMIA, Kind.NIVEL_DA_FABRICA, 50),
    MEMBRO_DO_GABINETE(Category.POLITICA, Kind.MINISTRO, 0),
    CHEFE_DE_ESTADO(Category.POLITICA, Kind.CHEFE_DE_ESTADO, 0),
    PRIMEIRA_VITORIA(Category.GUERRA, Kind.VITORIAS, 1),
    GUERREIRO(Category.GUERRA, Kind.VITORIAS, 10),
    COMANDANTE(Category.GUERRA, Kind.VITORIAS, 50),
    /** Dada aos assinantes que fundam o Estado na guerra de independência, não pela conferência. */
    ISYANCI(Category.GUERRA, Kind.INDEPENDENCIA, 0);

    public enum Category { SOCIAL, ECONOMIA, POLITICA, GUERRA }

    public enum Kind {
        ENTRAR, CIDADANIA, NIVEL, FABRICAS, TRABALHOS, SALDO, NIVEL_DA_FABRICA, MINISTRO, CHEFE_DE_ESTADO,
        VITORIAS, INDEPENDENCIA
    }

    private final Category category;
    private final Kind kind;
    private final long goal;

    Badge(Category category, Kind kind, long goal) {
        this.category = category;
        this.kind = kind;
        this.goal = goal;
    }

    public Category category() {
        return category;
    }

    public Kind kind() {
        return kind;
    }

    public long goal() {
        return goal;
    }
}
