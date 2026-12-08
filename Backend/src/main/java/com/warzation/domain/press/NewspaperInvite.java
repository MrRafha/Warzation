package com.warzation.domain.press;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.OffsetDateTime;

/** Convite para a equipe de um jornal; vale alguns dias. */
@Entity
@Table(name = "newspaper_invites")
@IdClass(NewspaperInvite.Key.class)
public class NewspaperInvite {

    public record Key(String newspaperId, String accountId) implements Serializable {
        public Key() {
            this(null, null);
        }
    }

    @Id
    @Column(name = "newspaper_id", nullable = false, length = 36)
    private String newspaperId;

    @Id
    @Column(name = "account_id", nullable = false, length = 50)
    private String accountId;

    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private NewspaperRole role;

    @Column(name = "invited_by", nullable = false, length = 50)
    private String invitedBy;

    @Column(name = "invited_at", nullable = false)
    private OffsetDateTime invitedAt;

    @Column(name = "expires_at", nullable = false)
    private OffsetDateTime expiresAt;

    protected NewspaperInvite() {
    }

    public NewspaperInvite(String newspaperId, String accountId, String worldId, NewspaperRole role,
            String invitedBy, OffsetDateTime at, OffsetDateTime expiresAt) {
        this.newspaperId = newspaperId;
        this.accountId = accountId;
        this.worldId = worldId;
        this.role = role;
        this.invitedBy = invitedBy;
        this.invitedAt = at;
        this.expiresAt = expiresAt;
    }

    public String getNewspaperId() {
        return newspaperId;
    }

    public String getAccountId() {
        return accountId;
    }

    public NewspaperRole getRole() {
        return role;
    }

    public String getInvitedBy() {
        return invitedBy;
    }

    public OffsetDateTime getInvitedAt() {
        return invitedAt;
    }

    public OffsetDateTime getExpiresAt() {
        return expiresAt;
    }
}
