package com.warzation.domain.world;

import com.warzation.domain.economy.Resource;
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

    /**
     * Dia do mundo a que se referem as cotas usadas abaixo. Num dia novo, o uso
     * volta a zero na primeira leitura: a virada não precisa tocar nas linhas.
     */
    @Column(name = "quota_day", nullable = false)
    private long quotaDay;

    @Column(name = "quota_used_couro", nullable = false)
    private long usedCouro;

    @Column(name = "quota_used_trm", nullable = false)
    private long usedTrm;

    @Column(name = "quota_used_petroleo", nullable = false)
    private long usedPetroleo;

    @Column(name = "quota_used_ouro", nullable = false)
    private long usedOuro;

    protected WorldProvince() {
    }

    public WorldProvince(String worldId, String scenarioId, String id, String countryId) {
        this.worldId = worldId;
        this.scenarioId = scenarioId;
        this.id = id;
        this.countryId = countryId;
    }

    /** Quanto do recurso já foi produzido na província no dia {@code day}. */
    public long quotaUsed(Resource resource, long day) {
        if (day != quotaDay) {
            return 0;
        }
        return switch (resource) {
            case COURO -> usedCouro;
            case TRM -> usedTrm;
            case PETROLEO -> usedPetroleo;
            case OURO -> usedOuro;
        };
    }

    /** Registra produção no dia; chamado com a linha bloqueada. */
    public void consumeQuota(Resource resource, long day, long units) {
        if (day != quotaDay) {
            quotaDay = day;
            usedCouro = 0;
            usedTrm = 0;
            usedPetroleo = 0;
            usedOuro = 0;
        }
        switch (resource) {
            case COURO -> usedCouro += units;
            case TRM -> usedTrm += units;
            case PETROLEO -> usedPetroleo += units;
            case OURO -> usedOuro += units;
        }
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
