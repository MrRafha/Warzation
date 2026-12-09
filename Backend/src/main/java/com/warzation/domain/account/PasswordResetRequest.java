package com.warzation.domain.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/** Pedido de "Esqueci minha senha"; o admin atende gerando uma senha provisória. */
@Entity
@Table(name = "password_reset_requests")
public class PasswordResetRequest {

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "account_id", nullable = false, length = 50)
    private String accountId;

    @Column(name = "email", nullable = false, length = 254)
    private String email;

    @Column(name = "requested_at", nullable = false, updatable = false)
    private OffsetDateTime requestedAt;

    @Column(name = "handled_at")
    private OffsetDateTime handledAt;

    protected PasswordResetRequest() {
    }

    public PasswordResetRequest(String id, String accountId, String email, OffsetDateTime requestedAt) {
        this.id = id;
        this.accountId = accountId;
        this.email = email;
        this.requestedAt = requestedAt;
    }

    public void handle(OffsetDateTime at) {
        this.handledAt = at;
    }

    public String getId() {
        return id;
    }

    public String getAccountId() {
        return accountId;
    }

    public String getEmail() {
        return email;
    }

    public OffsetDateTime getRequestedAt() {
        return requestedAt;
    }

    public OffsetDateTime getHandledAt() {
        return handledAt;
    }
}
