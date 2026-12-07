package com.warzation.domain.politics;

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

/**
 * Título de nobreza dado pelo monarca (Docs/01, seção 8.1): honorífico, sem
 * poder. Um por pessoa; cai se o titular deixa o país ou a monarquia acaba.
 */
@Entity
@Table(name = "noble_titles")
@IdClass(NobleTitle.Key.class)
public class NobleTitle {

    public enum Rank {
        DUQUE,
        CONDE,
        BARAO
    }

    @Id
    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Id
    @Column(name = "account_id", nullable = false, length = 50)
    private String accountId;

    @Column(name = "country_id", nullable = false, length = 10)
    private String countryId;

    @Enumerated(EnumType.STRING)
    @Column(name = "rank", nullable = false, length = 10)
    private Rank rank;

    @Column(name = "granted_at", nullable = false)
    private OffsetDateTime grantedAt;

    protected NobleTitle() {
    }

    public NobleTitle(String worldId, String countryId, String accountId, Rank rank, OffsetDateTime grantedAt) {
        this.worldId = worldId;
        this.countryId = countryId;
        this.accountId = accountId;
        this.rank = rank;
        this.grantedAt = grantedAt;
    }

    public String getWorldId() {
        return worldId;
    }

    public String getCountryId() {
        return countryId;
    }

    public String getAccountId() {
        return accountId;
    }

    public Rank getRank() {
        return rank;
    }

    public OffsetDateTime getGrantedAt() {
        return grantedAt;
    }

    public static class Key implements Serializable {
        private String worldId;
        private String accountId;

        protected Key() {
        }

        public Key(String worldId, String accountId) {
            this.worldId = worldId;
            this.accountId = accountId;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && Objects.equals(worldId, key.worldId)
                    && Objects.equals(accountId, key.accountId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(worldId, accountId);
        }
    }
}
