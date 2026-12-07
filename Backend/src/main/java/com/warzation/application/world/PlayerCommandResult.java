package com.warzation.application.world;

import java.util.UUID;

/** Resultado de uma ação do jogador; num reenvio, traz o estado atual sem repetir o efeito. */
public record PlayerCommandResult(UUID commandId, WorldCommandResult.Status status, PlayerView player) {
}
