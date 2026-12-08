package com.warzation.domain.world;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.OffsetDateTime;

/** Insígnia ganha por um jogador num mundo (Docs/01, seção 13.2). */
@Entity
@Table(name = "player_badges")
@IdClass(PlayerBadge.Key.class)
public class PlayerBadge {

    public record Key(String worldId, String accountId, Badge badge) implements Serializable {
        public Key() {
            this(null, null, null);
        }
    }

    @Id
    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Id
    @Column(name = "account_id", nullable = false, length = 50)
    private String accountId;

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "badge", nullable = false, length = 30)
    private Badge badge;

    @Column(name = "earned_at", nullable = false)
    private OffsetDateTime earnedAt;

    protected PlayerBadge() {
    }

    public PlayerBadge(String worldId, String accountId, Badge badge, OffsetDateTime earnedAt) {
        this.worldId = worldId;
        this.accountId = accountId;
        this.badge = badge;
        this.earnedAt = earnedAt;
    }

    public String getAccountId() {
        return accountId;
    }

    public Badge getBadge() {
        return badge;
    }

    public OffsetDateTime getEarnedAt() {
        return earnedAt;
    }
}
