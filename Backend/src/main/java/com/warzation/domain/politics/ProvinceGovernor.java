package com.warzation.domain.politics;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.OffsetDateTime;
import java.util.Objects;

/** Governador nomeado de uma província (Docs/01, seção 8.10). */
@Entity
@Table(name = "province_governors")
@IdClass(ProvinceGovernor.Key.class)
public class ProvinceGovernor {

    @Id
    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Id
    @Column(name = "province_id", nullable = false, length = 50)
    private String provinceId;

    @Column(name = "account_id", nullable = false, length = 50)
    private String accountId;

    @Column(name = "appointed_at", nullable = false)
    private OffsetDateTime appointedAt;

    protected ProvinceGovernor() {
    }

    public ProvinceGovernor(String worldId, String provinceId, String accountId, OffsetDateTime appointedAt) {
        this.worldId = worldId;
        this.provinceId = provinceId;
        this.accountId = accountId;
        this.appointedAt = appointedAt;
    }

    public void replace(String accountId, OffsetDateTime at) {
        this.accountId = accountId;
        this.appointedAt = at;
    }

    public String getProvinceId() {
        return provinceId;
    }

    public String getAccountId() {
        return accountId;
    }

    public static class Key implements Serializable {
        private String worldId;
        private String provinceId;

        protected Key() {
        }

        public Key(String worldId, String provinceId) {
            this.worldId = worldId;
            this.provinceId = provinceId;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && Objects.equals(worldId, key.worldId)
                    && Objects.equals(provinceId, key.provinceId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(worldId, provinceId);
        }
    }
}
