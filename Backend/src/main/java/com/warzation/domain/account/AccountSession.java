package com.warzation.domain.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.OffsetDateTime;

/** Sessão de login. O token só existe no aparelho do jogador; aqui fica o hash SHA-256. */
@Entity
@Table(name = "account_sessions")
public class AccountSession {

    @Id
    @Column(name = "token_hash", nullable = false, length = 64)
    private String tokenHash;

    @Column(name = "account_id", nullable = false, length = 50)
    private String accountId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "last_used_at", nullable = false)
    private OffsetDateTime lastUsedAt;

    @Column(name = "expires_at", nullable = false)
    private OffsetDateTime expiresAt;

    protected AccountSession() {
    }

    public AccountSession(String tokenHash, String accountId, OffsetDateTime now, Duration lifetime) {
        this.tokenHash = tokenHash;
        this.accountId = accountId;
        this.createdAt = now;
        this.lastUsedAt = now;
        this.expiresAt = now.plus(lifetime);
    }

    public boolean isExpired(OffsetDateTime now) {
        return !now.isBefore(expiresAt);
    }

    /**
     * Renova o prazo, no máximo uma vez a cada {@code every}, para não gravar a
     * cada requisição. Nunca encurta um prazo que já vai mais longe.
     */
    public boolean touch(OffsetDateTime now, Duration lifetime, Duration every) {
        if (now.isBefore(lastUsedAt.plus(every))) {
            return false;
        }
        this.lastUsedAt = now;
        OffsetDateTime renewed = now.plus(lifetime);
        if (renewed.isAfter(expiresAt)) {
            this.expiresAt = renewed;
        }
        return true;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public String getAccountId() {
        return accountId;
    }

    public OffsetDateTime getExpiresAt() {
        return expiresAt;
    }
}
