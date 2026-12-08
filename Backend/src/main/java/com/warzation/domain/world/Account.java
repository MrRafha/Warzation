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
