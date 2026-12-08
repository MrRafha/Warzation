package com.warzation.domain.world;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.OffsetDateTime;

/** Jogador bloqueado: não manda mensagem privada a quem bloqueou (Docs/01, seção 13.3). */
@Entity
@Table(name = "player_blocks")
@IdClass(PlayerBlock.Key.class)
public class PlayerBlock {

    public record Key(String worldId, String accountId, String blockedAccountId) implements Serializable {
        public Key() {
            this(null, null, null);
        }
    }

    @Id
    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Id
    @Column(name = "account_id", nullable = false, length = 50)
    private String accountId;

    @Id
    @Column(name = "blocked_account_id", nullable = false, length = 50)
    private String blockedAccountId;

    @Column(name = "blocked_at", nullable = false)
    private OffsetDateTime blockedAt;

    protected PlayerBlock() {
    }

    public PlayerBlock(String worldId, String accountId, String blockedAccountId, OffsetDateTime blockedAt) {
        this.worldId = worldId;
        this.accountId = accountId;
        this.blockedAccountId = blockedAccountId;
        this.blockedAt = blockedAt;
    }
}
