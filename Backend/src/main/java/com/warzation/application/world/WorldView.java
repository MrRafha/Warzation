package com.warzation.application.world;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Estado público de um mundo, para o lobby. {@code day} é o dia da temporada
 * (começa em 0), já com {@code GAME_SPEED} aplicado. {@code clock} é a
 * agenda da virada do dia, aplicada pelo servidor mesmo sem jogadores conectados.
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
        /** Nulo em mundo sem temporada, como o mundo único da Fase A. */
        Integer seasonDays,
        OffsetDateTime opensAt,
        OffsetDateTime registrationEndsAt,
        OffsetDateTime endsAt,
        String createdBy,
        List<Country> countries,
        Clock clock,
        /** Aviso do admin para todos (painel, Docs/06, seção 8.3); nulo sem aviso. */
        Notice notice) {

    public record Notice(String text, OffsetDateTime at) {
    }

    /** Viradas do dia aplicadas, descartadas após o servidor ficar desligado, e a próxima. */
    public record Clock(long daysProcessed, long daysSkipped, OffsetDateTime nextDayAt) {
    }

    /** País com população (jogadores ativos com essa cidadania) e número de províncias. */
    public record Country(String id, String name, int players, int provinces) {
    }
}
