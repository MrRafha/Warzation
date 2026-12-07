package com.warzation.domain.politics;

/**
 * Prédios de partido (Docs/01, seção 8.2), até o nível 5. O bônus vale só
 * para membros com dias suficientes de partido e some enquanto houver dívida
 * de manutenção.
 */
public enum PartyBuilding {
    /** +2% de XP por nível. */
    SEDE_FORMACAO,
    /** +1,5% de dano em todas as guerras por nível (aplicado com a guerra, Etapa A3). */
    QUARTEL_GENERAL,
    /** −3% no tempo de viagem por nível. */
    AGENCIA_VIAGENS,
    /** Jornal do partido: o porta-voz publica 1 texto por dia por nível (Etapa A4). */
    ASSESSORIA_IMPRENSA
}
