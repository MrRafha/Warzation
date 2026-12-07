package com.warzation.application.world;

import java.util.UUID;

/** Resultado de uma doação ou construção: a província e o jogador depois do comando. */
public record ProvinceCommandResult(UUID commandId, WorldCommandResult.Status status, ProvinceView province,
        PlayerView player) {
}
