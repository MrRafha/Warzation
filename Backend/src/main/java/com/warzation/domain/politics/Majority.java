package com.warzation.domain.politics;

/**
 * Regras de aprovação do parlamento (Docs/01, seção 8.5). Abstenções não
 * contam; sem nenhum voto, o projeto é rejeitado.
 */
public enum Majority {
    /** Sim > não. */
    SIMPLES(0),
    /** Sim > não e sim > metade de quem pode votar. */
    ABSOLUTA(0),
    /** Absoluta e sim ≥ 70% dos votos dados. */
    ABSOLUTA_70(70),
    /** Absoluta e sim ≥ 80% dos votos dados. */
    ABSOLUTA_80(80);

    private final int minPercentOfCast;

    Majority(int minPercentOfCast) {
        this.minPercentOfCast = minPercentOfCast;
    }

    public boolean approves(int yes, int no, int eligible) {
        if (yes <= no) {
            return false;
        }
        if (this == SIMPLES) {
            return true;
        }
        if ((long) yes * 2 <= eligible) {
            return false;
        }
        return (long) yes * 100 >= (long) minPercentOfCast * (yes + no);
    }
}
