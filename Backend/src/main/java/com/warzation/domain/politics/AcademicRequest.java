package com.warzation.domain.politics;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.OffsetDateTime;
import java.util.Objects;

/** Pedido de carreira acadêmica numa província, esperando aprovação (Docs/01, seção 6). */
@Entity
@Table(name = "academic_requests")
@IdClass(AcademicRequest.Key.class)
public class AcademicRequest {

    @Id
    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Id
    @Column(name = "account_id", nullable = false, length = 50)
    private String accountId;

    @Column(name = "province_id", nullable = false, length = 50)
    private String provinceId;

    @Column(name = "requested_at", nullable = false)
    private OffsetDateTime requestedAt;

    protected AcademicRequest() {
    }

    public AcademicRequest(String worldId, String accountId, String provinceId, OffsetDateTime requestedAt) {
        this.worldId = worldId;
        this.accountId = accountId;
        this.provinceId = provinceId;
        this.requestedAt = requestedAt;
    }

    public void replace(String provinceId, OffsetDateTime at) {
        this.provinceId = provinceId;
        this.requestedAt = at;
    }

    public String getAccountId() {
        return accountId;
    }

    public String getProvinceId() {
        return provinceId;
    }

    public OffsetDateTime getRequestedAt() {
        return requestedAt;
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
