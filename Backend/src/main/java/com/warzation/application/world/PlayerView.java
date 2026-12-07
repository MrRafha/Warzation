package com.warzation.application.world;

import java.time.OffsetDateTime;

/**
 * Estado do próprio jogador no mundo, no instante da leitura: o HP já vem com a
 * regeneração aplicada e a localização já considera a chegada da viagem.
 */
public record PlayerView(
        String worldId,
        String accountId,
        String name,
        int level,
        long xp,
        long xpToNextLevel,
        int hp,
        int maxHp,
        Regen regen,
        long money,
        int diamonds,
        int pills,
        OffsetDateTime pillReadyAt,
        Place citizenship,
        Place location,
        Travel travel,
        OffsetDateTime joinedAt) {

    public record Place(String id, String name) {
    }

    /**
     * Regeneração do HP: {@code perTick} a cada {@code tickSeconds} (com
     * GAME_SPEED). {@code nextAt} e {@code fullAt} são nulos com o HP cheio.
     */
    public record Regen(int perTick, long tickSeconds, OffsetDateTime nextAt, OffsetDateTime fullAt) {
    }

    /** Viagem em curso: a localização muda para {@code to} em {@code arrivesAt}. */
    public record Travel(Place to, OffsetDateTime arrivesAt) {
    }
}
