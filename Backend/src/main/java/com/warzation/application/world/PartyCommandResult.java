package com.warzation.application.world;

import java.util.UUID;

/** Resultado de um comando de partido: o partido e o jogador depois do comando. */
public record PartyCommandResult(UUID commandId, WorldCommandResult.Status status, PartyView party,
        PlayerView player) {
}
