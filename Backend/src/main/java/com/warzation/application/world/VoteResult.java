package com.warzation.application.world;

import java.util.UUID;

/** Resultado de um voto: a política do país depois dele. */
public record VoteResult(UUID commandId, WorldCommandResult.Status status, PoliticsView politics) {
}
