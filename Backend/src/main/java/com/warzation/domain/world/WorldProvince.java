package com.warzation.domain.world;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

/** Província de um mundo, copiada do cenário, com o país dono. */
@Entity
@Table(name = "world_provinces")
@IdClass(WorldKey.class)
public class WorldProvince {

    @Id
    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Id
    @Column(name = "id", nullable = false, length = 50)
    private String id;

    @Column(name = "scenario_id", nullable = false, length = 50)
    private String scenarioId;

    @Column(name = "country_id", nullable = false, length = 10)
    private String countryId;

    protected WorldProvince() {
    }

    public WorldProvince(String worldId, String scenarioId, String id, String countryId) {
        this.worldId = worldId;
        this.scenarioId = scenarioId;
        this.id = id;
        this.countryId = countryId;
    }

    public String getWorldId() {
        return worldId;
    }

    public String getId() {
        return id;
    }

    public String getCountryId() {
        return countryId;
    }
}
