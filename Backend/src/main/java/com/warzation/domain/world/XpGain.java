package com.warzation.domain.world;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/** XP ganho, para o histórico do perfil (Docs/01, seção 13). */
@Entity
@Table(name = "xp_gains")
public class XpGain {

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Column(name = "account_id", nullable = false, length = 50)
    private String accountId;

    /** TRABALHO, GUERRA ou MISSAO. */
    @Column(name = "source", nullable = false, length = 20)
    private String source;

    @Column(name = "amount", nullable = false)
    private long amount;

    @Column(name = "gained_at", nullable = false)
    private OffsetDateTime gainedAt;

    protected XpGain() {
    }

    public XpGain(String id, String worldId, String accountId, String source, long amount, OffsetDateTime at) {
        this.id = id;
        this.worldId = worldId;
        this.accountId = accountId;
        this.source = source;
        this.amount = amount;
        this.gainedAt = at;
    }

    public String getSource() {
        return source;
    }

    public long getAmount() {
        return amount;
    }

    public OffsetDateTime getGainedAt() {
        return gainedAt;
    }
}
