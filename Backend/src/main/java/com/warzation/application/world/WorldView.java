package com.warzation.application.world;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Estado público de um mundo, para o lobby. {@code day} é o dia da temporada
 * (começa em 0), já com {@code GAME_SPEED} aplicado.
 */
public record WorldView(
        String id,
        String name,
        String scenarioId,
        String status,
        boolean acceptingPlayers,
        int players,
        int maxPlayers,
        int day,
        int seasonDays,
        OffsetDateTime opensAt,
        OffsetDateTime registrationEndsAt,
        OffsetDateTime endsAt,
        String createdBy,
        List<Country> countries) {

    /** País com população (jogadores ativos com essa cidadania) e número de províncias. */
    public record Country(String id, String name, int players, int provinces) {
    }
}
