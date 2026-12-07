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
 * Visto de um jogador para um país (Docs/01, seção 8.8). Não vence; cai por
 * revogação ou quando o jogador ganha o 4º visto aprovado.
 */
@Entity
@Table(name = "visas")
@IdClass(Visa.Key.class)
public class Visa {

    public enum Status { PENDENTE, APROVADO, RECUSADO, REVOGADO, SUBSTITUIDO }

    @Id
    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Id
    @Column(name = "country_id", nullable = false, length = 10)
    private String countryId;

    @Id
    @Column(name = "account_id", nullable = false, length = 50)
    private String accountId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private Status status;

    @Column(name = "requested_at", nullable = false)
    private OffsetDateTime requestedAt;

    @Column(name = "decided_at")
    private OffsetDateTime decidedAt;

    @Column(name = "decided_by", length = 50)
    private String decidedBy;

    protected Visa() {
    }

    public Visa(String worldId, String countryId, String accountId, OffsetDateTime requestedAt) {
        this.worldId = worldId;
        this.countryId = countryId;
        this.accountId = accountId;
        request(requestedAt);
    }

    /** Pede de novo depois de recusa, revogação ou substituição. */
    public void request(OffsetDateTime at) {
        this.status = Status.PENDENTE;
        this.requestedAt = at;
        this.decidedAt = null;
        this.decidedBy = null;
    }

    public void decide(Status status, String by, OffsetDateTime at) {
        this.status = status;
        this.decidedBy = by;
        this.decidedAt = at;
    }

    public String getCountryId() {
        return countryId;
    }

    public String getAccountId() {
        return accountId;
    }

    public Status getStatus() {
        return status;
    }

    public OffsetDateTime getRequestedAt() {
        return requestedAt;
    }

    public OffsetDateTime getDecidedAt() {
        return decidedAt;
    }

    public static class Key implements Serializable {
        private String worldId;
        private String countryId;
        private String accountId;

        protected Key() {
        }

        public Key(String worldId, String countryId, String accountId) {
            this.worldId = worldId;
            this.countryId = countryId;
            this.accountId = accountId;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && Objects.equals(worldId, key.worldId)
                    && Objects.equals(countryId, key.countryId) && Objects.equals(accountId, key.accountId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(worldId, countryId, accountId);
        }
    }
}
