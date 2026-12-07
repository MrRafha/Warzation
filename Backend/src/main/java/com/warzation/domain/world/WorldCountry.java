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

    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    @Column(name = "government_form", nullable = false, length = 20)
    private com.warzation.domain.politics.GovernmentForm governmentForm =
            com.warzation.domain.politics.GovernmentForm.REPUBLICA;

    /** Chefe de Estado; nulo até a primeira eleição. */
    @Column(name = "head_account_id", length = 50)
    private String headAccountId;

    /** Cadeiras do parlamento a partir da próxima eleição (lei Tamanho do parlamento). */
    @Column(name = "parliament_size", nullable = false)
    private int parliamentSize = 50;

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

    public void setHead(String accountId) {
        this.headAccountId = accountId;
    }

    public com.warzation.domain.politics.GovernmentForm getGovernmentForm() {
        return governmentForm;
    }

    public String getHeadAccountId() {
        return headAccountId;
    }

    public int getParliamentSize() {
        return parliamentSize;
    }

    public long getTreasury() {
        return treasury;
    }
}
