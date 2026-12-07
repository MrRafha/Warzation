package com.warzation.domain.economy;

/**
 * Como o dono paga quem trabalha (Docs/01, seção 5.1): salário fixo por turno,
 * tirado do caixa da fábrica, ou uma porcentagem do que o turno produz.
 */
public enum WageMode {
    FIXED,
    PERCENT
}
