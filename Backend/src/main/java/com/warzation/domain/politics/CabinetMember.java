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

/** Ministro de um país (Docs/01, seção 8.6). */
@Entity
@Table(name = "cabinet_members")
@IdClass(CabinetMember.Key.class)
public class CabinetMember {

    @Id
    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Id
    @Column(name = "country_id", nullable = false, length = 10)
    private String countryId;

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 30)
    private CabinetRole role;

    @Column(name = "account_id", nullable = false, length = 50)
    private String accountId;

    @Column(name = "appointed_at", nullable = false)
    private OffsetDateTime appointedAt;

    protected CabinetMember() {
    }

    public CabinetMember(String worldId, String countryId, CabinetRole role, String accountId,
            OffsetDateTime appointedAt) {
        this.worldId = worldId;
        this.countryId = countryId;
        this.role = role;
        this.accountId = accountId;
        this.appointedAt = appointedAt;
    }

    public String getCountryId() {
        return countryId;
    }

    public CabinetRole getRole() {
        return role;
    }

    public String getAccountId() {
        return accountId;
    }

    public static class Key implements Serializable {
        private String worldId;
        private String countryId;
        private CabinetRole role;

        protected Key() {
        }

        public Key(String worldId, String countryId, CabinetRole role) {
            this.worldId = worldId;
            this.countryId = countryId;
            this.role = role;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && Objects.equals(worldId, key.worldId)
                    && Objects.equals(countryId, key.countryId) && role == key.role;
        }

        @Override
        public int hashCode() {
            return Objects.hash(worldId, countryId, role);
        }
    }
}
