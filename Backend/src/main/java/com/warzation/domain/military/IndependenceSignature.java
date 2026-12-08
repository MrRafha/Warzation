package com.warzation.domain.military;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.OffsetDateTime;
import java.util.Objects;

/** Assinatura da declaração: 250 diamantes e um lema. */
@Entity
@Table(name = "independence_signatures")
@IdClass(IndependenceSignature.Key.class)
public class IndependenceSignature {

    @Id
    @Column(name = "declaration_id", nullable = false, length = 36)
    private String declarationId;

    @Id
    @Column(name = "account_id", nullable = false, length = 50)
    private String accountId;

    @Column(name = "motto", nullable = false, length = 100)
    private String motto;

    @Column(name = "diamonds", nullable = false)
    private int diamonds;

    @Column(name = "signed_at", nullable = false)
    private OffsetDateTime signedAt;

    protected IndependenceSignature() {
    }

    public IndependenceSignature(String declarationId, String accountId, String motto, int diamonds,
            OffsetDateTime signedAt) {
        this.declarationId = declarationId;
        this.accountId = accountId;
        this.motto = motto;
        this.diamonds = diamonds;
        this.signedAt = signedAt;
    }

    public String getDeclarationId() {
        return declarationId;
    }

    public String getAccountId() {
        return accountId;
    }

    public String getMotto() {
        return motto;
    }

    public int getDiamonds() {
        return diamonds;
    }

    public OffsetDateTime getSignedAt() {
        return signedAt;
    }

    public static class Key implements Serializable {

        private String declarationId;
        private String accountId;

        public Key() {
        }

        public Key(String declarationId, String accountId) {
            this.declarationId = declarationId;
            this.accountId = accountId;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && Objects.equals(declarationId, key.declarationId)
                    && Objects.equals(accountId, key.accountId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(declarationId, accountId);
        }
    }
}
