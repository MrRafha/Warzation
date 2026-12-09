package com.warzation.domain.world;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/** Conta global. Guarda o único mundo ativo da conta. */
@Entity
@Table(name = "accounts")
public class Account {

    @Id
    @Column(name = "id", nullable = false, length = 50)
    private String id;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "active_world_id", length = 36)
    private String activeWorldId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected Account() {
    }

    public Account(String id, String name, OffsetDateTime createdAt) {
        this.id = id;
        this.name = name;
        this.createdAt = createdAt;
    }

    /** Banida pelo admin: não entra em mundo nenhum até ser liberada. */
    @Column(name = "banned_at")
    private OffsetDateTime bannedAt;

    @Column(name = "ban_reason", length = 200)
    private String banReason;

    public void ban(String reason, OffsetDateTime at) {
        this.bannedAt = at;
        this.banReason = reason;
        this.activeWorldId = null;
    }

    public void unban() {
        this.bannedAt = null;
        this.banReason = null;
    }

    public boolean isBanned() {
        return bannedAt != null;
    }

    public OffsetDateTime getBannedAt() {
        return bannedAt;
    }

    public String getBanReason() {
        return banReason;
    }

    /** E-mail do login, já em minúsculas; nulo nas contas antigas até o admin ligar um. */
    @Column(name = "email", length = 254)
    private String email;

    /** Hash BCrypt da senha; nulo enquanto a conta não tem senha. */
    @Column(name = "password_hash", length = 100)
    private String passwordHash;

    /** Quando aceitou os Termos e regras, e qual versão; nulo nas contas antigas. */
    @Column(name = "terms_accepted_at")
    private java.time.OffsetDateTime termsAcceptedAt;

    @Column(name = "terms_version", length = 20)
    private String termsVersion;

    public void acceptTerms(String version, java.time.OffsetDateTime at) {
        this.termsVersion = version;
        this.termsAcceptedAt = at;
    }

    public String getTermsVersion() {
        return termsVersion;
    }

    public void setCredentials(String email, String passwordHash) {
        this.email = email;
        this.passwordHash = passwordHash;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void enterWorld(String worldId) {
        this.activeWorldId = worldId;
    }

    public void leaveWorld() {
        this.activeWorldId = null;
    }

    public void rename(String name) {
        this.name = name;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public String getActiveWorldId() {
        return activeWorldId;
    }
}
