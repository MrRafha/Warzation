package com.warzation.domain.world;

import java.io.Serializable;
import java.util.Objects;

/** Chave composta (mundo, id) de países e províncias de um mundo. */
public class WorldKey implements Serializable {

    private String worldId;
    private String id;

    protected WorldKey() {
    }

    public WorldKey(String worldId, String id) {
        this.worldId = worldId;
        this.id = id;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof WorldKey key && Objects.equals(worldId, key.worldId) && Objects.equals(id, key.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(worldId, id);
    }
}
