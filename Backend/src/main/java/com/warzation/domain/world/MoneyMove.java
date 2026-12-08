package com.warzation.domain.world;

/**
 * Uma entrada (valor positivo) ou saída (negativo) de dinheiro do jogador,
 * com o motivo (Docs/06, T4). Fica pendente no jogador até ele ser gravado.
 */
public record MoneyMove(String reason, long amount) {

    public static final String TRABALHO = "TRABALHO";
    public static final String FABRICA = "FABRICA";
    public static final String MERCADO = "MERCADO";
    public static final String LEILAO = "LEILAO";
    public static final String EXERCITO = "EXERCITO";
    public static final String GUERRA = "GUERRA";
    public static final String VIAGEM = "VIAGEM";
    public static final String MISSAO = "MISSAO";
    public static final String TRANSFERENCIA = "TRANSFERENCIA";
    public static final String PARTIDO = "PARTIDO";
    public static final String JORNAL = "JORNAL";
    public static final String PROVINCIA = "PROVINCIA";
    public static final String HABILIDADE = "HABILIDADE";
    public static final String ADMIN = "ADMIN";
}
