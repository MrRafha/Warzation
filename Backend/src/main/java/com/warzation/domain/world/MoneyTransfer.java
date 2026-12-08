package com.warzation.domain.world;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/** Dinheiro enviado de um jogador a outro: na hora e sem volta. */
@Entity
@Table(name = "money_transfers")
public class MoneyTransfer {

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Column(name = "from_account_id", nullable = false, length = 50)
    private String fromAccountId;

    @Column(name = "to_account_id", nullable = false, length = 50)
    private String toAccountId;

    @Column(name = "amount", nullable = false)
    private long amount;

    @Column(name = "sent_at", nullable = false)
    private OffsetDateTime sentAt;

    protected MoneyTransfer() {
    }

    public MoneyTransfer(String id, String worldId, String fromAccountId, String toAccountId, long amount,
            OffsetDateTime at) {
        this.id = id;
        this.worldId = worldId;
        this.fromAccountId = fromAccountId;
        this.toAccountId = toAccountId;
        this.amount = amount;
        this.sentAt = at;
    }

    public String getId() {
        return id;
    }

    public String getFromAccountId() {
        return fromAccountId;
    }

    public String getToAccountId() {
        return toAccountId;
    }

    public long getAmount() {
        return amount;
    }

    public OffsetDateTime getSentAt() {
        return sentAt;
    }
}
