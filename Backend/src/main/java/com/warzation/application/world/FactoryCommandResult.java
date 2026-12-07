package com.warzation.application.world;

import java.util.UUID;

/**
 * Resultado de uma ação de fábrica ou de trabalho. {@code factory} é a fábrica
 * envolvida; {@code work} só vem no turno aplicado (num reenvio é nulo).
 */
public record FactoryCommandResult(
        UUID commandId,
        WorldCommandResult.Status status,
        PlayerView player,
        FactoryView factory,
        WorkView work) {
}
