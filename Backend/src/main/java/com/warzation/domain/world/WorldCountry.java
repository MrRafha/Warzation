package com.warzation.domain.world;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

/** País de um mundo; no começo, um por estado do cenário. */
@Entity
@Table(name = "world_countries")
@IdClass(WorldKey.class)
public class WorldCountry {

    @Id
    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Id
    @Column(name = "id", nullable = false, length = 10)
    private String id;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "treasury", nullable = false)
    private long treasury;

    protected WorldCountry() {
    }

    public WorldCountry(String worldId, String id, String name) {
        this.worldId = worldId;
        this.id = id;
        this.name = name;
    }

    public String getWorldId() {
        return worldId;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public long getTreasury() {
        return treasury;
    }
}
