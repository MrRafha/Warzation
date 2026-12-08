package com.warzation.domain.military;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.OffsetDateTime;
import java.util.Objects;

/** Quem lutou numa guerra, de que lado (fixo depois do primeiro golpe) e quanto dano somou. */
@Entity
@Table(name = "war_participants")
@IdClass(WarParticipant.Key.class)
public class WarParticipant {

    @Id
    @Column(name = "war_id", nullable = false, length = 36)
    private String warId;

    @Id
    @Column(name = "account_id", nullable = false, length = 50)
    private String accountId;

    @Enumerated(EnumType.STRING)
    @Column(name = "side", nullable = false, length = 10)
    private War.Side side;

    @Column(name = "damage", nullable = false)
    private long damage;

    @Column(name = "hits", nullable = false)
    private int hits;

    @Column(name = "last_hit_at")
    private OffsetDateTime lastHitAt;

    protected WarParticipant() {
    }

    public WarParticipant(String warId, String accountId, War.Side side) {
        this.warId = warId;
        this.accountId = accountId;
        this.side = side;
    }

    public void hit(long amount, OffsetDateTime at) {
        damage += amount;
        hits++;
        lastHitAt = at;
    }

    public String getWarId() {
        return warId;
    }

    public OffsetDateTime getLastHitAt() {
        return lastHitAt;
    }

    public String getAccountId() {
        return accountId;
    }

    public War.Side getSide() {
        return side;
    }

    public long getDamage() {
        return damage;
    }

    public int getHits() {
        return hits;
    }

    public static class Key implements Serializable {
        private String warId;
        private String accountId;

        protected Key() {
        }

        public Key(String warId, String accountId) {
            this.warId = warId;
            this.accountId = accountId;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && Objects.equals(warId, key.warId)
                    && Objects.equals(accountId, key.accountId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(warId, accountId);
        }
    }
}
