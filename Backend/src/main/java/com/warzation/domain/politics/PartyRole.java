package com.warzation.domain.politics;

/** Cargos do partido (Docs/01, seção 8.2): 5 pessoas além dos membros comuns. */
public enum PartyRole {
    LIDER(1),
    VICE(1),
    PORTA_VOZ(1),
    SECRETARIO(2),
    MEMBRO(Integer.MAX_VALUE);

    private final int seats;

    PartyRole(int seats) {
        this.seats = seats;
    }

    /** Quantas pessoas podem ocupar o cargo ao mesmo tempo. */
    public int seats() {
        return seats;
    }

    /** Aprova ou recusa pedidos de entrada num partido fechado. */
    public boolean handlesRequests() {
        return this == LIDER || this == VICE || this == SECRETARIO;
    }
}
