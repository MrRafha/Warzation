package com.warzation.domain.world;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/** Jogador: o personagem de uma conta dentro de um mundo. */
@Entity
@Table(name = "world_players")
@IdClass(WorldPlayerKey.class)
public class WorldPlayer {

    @Id
    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Id
    @Column(name = "account_id", nullable = false, length = 50)
    private String accountId;

    @Column(name = "level", nullable = false)
    private int level;

    @Column(name = "xp", nullable = false)
    private long xp;

    @Column(name = "hp", nullable = false)
    private int hp;

    @Column(name = "hp_updated_at", nullable = false)
    private OffsetDateTime hpUpdatedAt;

    @Column(name = "money", nullable = false)
    private long money;

    @Column(name = "diamonds", nullable = false)
    private int diamonds;

    @Column(name = "pills", nullable = false)
    private int pills;

    @Column(name = "citizenship_country_id", nullable = false, length = 10)
    private String citizenshipCountryId;

    @Column(name = "location_province_id", nullable = false, length = 50)
    private String locationProvinceId;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private OffsetDateTime joinedAt;

    @Column(name = "left_at")
    private OffsetDateTime leftAt;

    protected WorldPlayer() {
    }

    public WorldPlayer(String worldId, String accountId, String citizenshipCountryId, String locationProvinceId,
            long startingMoney, int maxHp, OffsetDateTime joinedAt) {
        this.worldId = worldId;
        this.accountId = accountId;
        this.level = 1;
        this.xp = 0;
        this.hp = maxHp;
        this.hpUpdatedAt = joinedAt;
        this.money = startingMoney;
        this.citizenshipCountryId = citizenshipCountryId;
        this.locationProvinceId = locationProvinceId;
        this.joinedAt = joinedAt;
    }

    public boolean isActive() {
        return leftAt == null;
    }

    public void leave(OffsetDateTime at) {
        this.leftAt = at;
    }

    /** Volta ao mundo com o mesmo personagem. */
    public void rejoin() {
        this.leftAt = null;
    }

    public String getWorldId() {
        return worldId;
    }

    public String getAccountId() {
        return accountId;
    }

    public int getLevel() {
        return level;
    }

    public long getXp() {
        return xp;
    }

    public int getHp() {
        return hp;
    }

    public OffsetDateTime getHpUpdatedAt() {
        return hpUpdatedAt;
    }

    public long getMoney() {
        return money;
    }

    public int getDiamonds() {
        return diamonds;
    }

    public int getPills() {
        return pills;
    }

    public String getCitizenshipCountryId() {
        return citizenshipCountryId;
    }

    public String getLocationProvinceId() {
        return locationProvinceId;
    }

    public OffsetDateTime getJoinedAt() {
        return joinedAt;
    }

    public OffsetDateTime getLeftAt() {
        return leftAt;
    }
}
