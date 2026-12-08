package com.warzation.domain.market;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.OffsetDateTime;

/** Fábrica anunciada no leilão: fila, leilão de 24 horas e resultado (Docs/01, seção 5.5). */
@Entity
@Table(name = "factory_auctions")
public class FactoryAuction {

    public enum Status {
        /** Esperando a abertura diária; não sai mais da fila. */
        FILA,
        ABERTO,
        VENDIDO,
        /** Ninguém deu lance: a fábrica ficou com o dono. */
        DEVOLVIDO
    }

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Column(name = "factory_id", nullable = false, length = 36)
    private String factoryId;

    @Column(name = "seller_account_id", nullable = false, length = 50)
    private String sellerAccountId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private Status status;

    @Column(name = "queued_at", nullable = false)
    private OffsetDateTime queuedAt;

    @Column(name = "starts_at")
    private OffsetDateTime startsAt;

    @Column(name = "ends_at")
    private OffsetDateTime endsAt;

    @Column(name = "min_bid", nullable = false)
    private int minBid;

    @Column(name = "top_account_id", length = 50)
    private String topAccountId;

    @Column(name = "top_bid", nullable = false)
    private int topBid;

    @Column(name = "resolved_at")
    private OffsetDateTime resolvedAt;

    protected FactoryAuction() {
    }

    public FactoryAuction(String id, String worldId, String factoryId, String sellerAccountId, int minBid,
            OffsetDateTime at) {
        this.id = id;
        this.worldId = worldId;
        this.factoryId = factoryId;
        this.sellerAccountId = sellerAccountId;
        this.minBid = minBid;
        this.status = Status.FILA;
        this.queuedAt = at;
    }

    public void open(OffsetDateTime startsAt, OffsetDateTime endsAt) {
        this.status = Status.ABERTO;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
    }

    public void bid(String accountId, int amount) {
        this.topAccountId = accountId;
        this.topBid = amount;
    }

    public void extend(Duration extra) {
        this.endsAt = endsAt.plus(extra);
    }

    public void resolve(OffsetDateTime at) {
        this.status = topAccountId == null ? Status.DEVOLVIDO : Status.VENDIDO;
        this.resolvedAt = at;
    }

    public boolean isOpenAt(OffsetDateTime now) {
        return status == Status.ABERTO && now.isBefore(endsAt);
    }

    public String getId() {
        return id;
    }

    public String getWorldId() {
        return worldId;
    }

    public String getFactoryId() {
        return factoryId;
    }

    public String getSellerAccountId() {
        return sellerAccountId;
    }

    public Status getStatus() {
        return status;
    }

    public OffsetDateTime getQueuedAt() {
        return queuedAt;
    }

    public OffsetDateTime getStartsAt() {
        return startsAt;
    }

    public OffsetDateTime getEndsAt() {
        return endsAt;
    }

    public int getMinBid() {
        return minBid;
    }

    public String getTopAccountId() {
        return topAccountId;
    }

    public int getTopBid() {
        return topBid;
    }

    public OffsetDateTime getResolvedAt() {
        return resolvedAt;
    }
}
