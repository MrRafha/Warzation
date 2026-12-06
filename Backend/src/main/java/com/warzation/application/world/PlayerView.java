package com.warzation.application.world;

import java.time.OffsetDateTime;

/** Estado do próprio jogador no mundo. */
public record PlayerView(
        String worldId,
        String accountId,
        String name,
        int level,
        long xp,
        int hp,
        int maxHp,
        long money,
        int diamonds,
        int pills,
        Place citizenship,
        Place location,
        OffsetDateTime joinedAt) {

    public record Place(String id, String name) {
    }
}
