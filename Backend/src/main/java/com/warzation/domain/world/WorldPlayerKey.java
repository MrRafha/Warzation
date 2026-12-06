package com.warzation.domain.world;

import java.io.Serializable;
import java.util.Objects;

/** Chave (mundo, conta) do jogador. */
public class WorldPlayerKey implements Serializable {

    private String worldId;
    private String accountId;

    protected WorldPlayerKey() {
    }

    public WorldPlayerKey(String worldId, String accountId) {
        this.worldId = worldId;
        this.accountId = accountId;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof WorldPlayerKey key
                && Objects.equals(worldId, key.worldId) && Objects.equals(accountId, key.accountId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(worldId, accountId);
    }
}
