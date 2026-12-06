package com.warzation.domain.world;

/**
 * Ciclo de vida de um mundo (Docs/02, Etapa 0). {@code OPEN} aceita jogadores
 * até o fim do cadastro; as demais transições chegam com o calendário da
 * temporada.
 */
public enum WorldStatus {
    SCHEDULED,
    OPEN,
    RUNNING,
    FINISHED,
    ARCHIVED
}
