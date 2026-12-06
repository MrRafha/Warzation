package com.warzation.application.world;

/** Ação recusada por uma regra do mundo (mundo cheio, cadastro encerrado...). */
public class WorldRuleException extends RuntimeException {

    public enum Reason {
        WORLD_NOT_OPEN,
        REGISTRATION_CLOSED,
        WORLD_FULL,
        ALREADY_JOINED,
        /** A conta já tem outro mundo ativo. */
        ACTIVE_IN_OTHER_WORLD,
        /** Quem volta a um mundo mantém a cidadania que tinha. */
        CITIZENSHIP_LOCKED,
        /** Ação ou leitura reservada a jogadores ativos do mundo (403). */
        NOT_IN_WORLD;

        public boolean isForbidden() {
            return this == NOT_IN_WORLD;
        }
    }

    private final Reason reason;

    public WorldRuleException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }
}
