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
        NOT_IN_WORLD,
        /** Pílulas insuficientes para a quantidade pedida. */
        NOT_ENOUGH_PILLS,
        /** Ainda na espera entre usos de pílulas. */
        PILL_COOLDOWN,
        /** O HP já está cheio. */
        HP_FULL,
        NOT_ENOUGH_MONEY,
        /** Uma viagem já está em curso. */
        ALREADY_TRAVELING,
        /** O destino é a província onde o jogador já está. */
        ALREADY_THERE,
        /** Falta o nível de habilidade exigido (ex.: Cientista 100 para fábricas de recurso). */
        SKILL_REQUIRED,
        /** Ação reservada ao dono da fábrica (403). */
        NOT_FACTORY_OWNER,
        /** A fábrica não tem vaga de trabalhador. */
        FACTORY_FULL,
        /** O jogador já tem emprego; precisa sair antes. */
        ALREADY_EMPLOYED,
        NO_JOB,
        /** A ação exige estar na província da fábrica. */
        NOT_AT_FACTORY,
        /** A ação exige não estar em viagem. */
        TRAVELING,
        NOT_ENOUGH_HP,
        NOT_ENOUGH_DIAMONDS,
        /** O caixa da fábrica não cobre o salário fixo ou o saque. */
        NOT_ENOUGH_CASH,
        /** A cota diária do recurso na província acabou. */
        QUOTA_EXHAUSTED,
        /** O armazém do trabalhador não cabe a parte dele. */
        WAREHOUSE_FULL,
        /** Já há uma habilidade subindo (uma por vez). */
        ALREADY_UPGRADING,
        /** A habilidade já está no nível máximo. */
        MAX_LEVEL,
        /** A soma das passivas passa do nível do jogador. */
        NOT_ENOUGH_PASSIVE_POINTS,
        /** Doação maior que o estoque do armazém. */
        NOT_ENOUGH_RESOURCES,
        /** O tesouro da província não cobre os prédios. */
        NOT_ENOUGH_TREASURY,
        /** Só cidadãos do país dono da província constroem nela (provisório até a A2). */
        NOT_CITIZEN;

        public boolean isForbidden() {
            return this == NOT_IN_WORLD || this == NOT_FACTORY_OWNER;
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
