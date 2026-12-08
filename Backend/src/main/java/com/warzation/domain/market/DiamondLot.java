package com.warzation.domain.market;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/** Lote de diamantes do sistema, leiloado por 1 hora (Docs/01, seção 5.5). */
@Entity
@Table(name = "diamond_lots")
public class DiamondLot {

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Column(name = "starts_at", nullable = false)
    private OffsetDateTime startsAt;

    @Column(name = "ends_at", nullable = false)
    private OffsetDateTime endsAt;

    @Column(name = "diamonds", nullable = false)
    private int diamonds;

    @Column(name = "top_account_id", length = 50)
    private String topAccountId;

    @Column(name = "top_bid", nullable = false)
    private long topBid;

    @Column(name = "resolved_at")
    private OffsetDateTime resolvedAt;

    protected DiamondLot() {
    }

    public DiamondLot(String id, String worldId, OffsetDateTime startsAt, OffsetDateTime endsAt, int diamonds) {
        this.id = id;
        this.worldId = worldId;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.diamonds = diamonds;
    }

    public void bid(String accountId, long amount) {
        this.topAccountId = accountId;
        this.topBid = amount;
    }

    public void resolve(OffsetDateTime at) {
        this.resolvedAt = at;
    }

    public boolean isOpenAt(OffsetDateTime now) {
        return resolvedAt == null && !now.isBefore(startsAt) && now.isBefore(endsAt);
    }

    public String getId() {
        return id;
    }

    public String getWorldId() {
        return worldId;
    }

    public OffsetDateTime getStartsAt() {
        return startsAt;
    }

    public OffsetDateTime getEndsAt() {
        return endsAt;
    }

    public int getDiamonds() {
        return diamonds;
    }

    public String getTopAccountId() {
        return topAccountId;
    }

    public long getTopBid() {
        return topBid;
    }

    public OffsetDateTime getResolvedAt() {
        return resolvedAt;
    }
}
