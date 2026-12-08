package com.warzation.domain.market;

import com.warzation.domain.economy.Resource;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/**
 * Anúncio de venda no mercado (Docs/01, seção 5.4): o recurso sai do armazém
 * ao anunciar e o dinheiro entra a cada compra, mesmo parcial.
 */
@Entity
@Table(name = "market_offers")
public class MarketOffer {

    /** ABERTA: à venda; VENDIDA: acabou; CANCELADA: o vendedor tirou, e o resto voltou ao armazém. */
    public enum Status { ABERTA, VENDIDA, CANCELADA }

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Column(name = "seller_account_id", nullable = false, length = 50)
    private String sellerAccountId;

    @Enumerated(EnumType.STRING)
    @Column(name = "resource", nullable = false, length = 20)
    private Resource resource;

    @Column(name = "price", nullable = false)
    private long price;

    @Column(name = "units", nullable = false)
    private long units;

    @Column(name = "units_left", nullable = false)
    private long unitsLeft;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private Status status;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "closed_at")
    private OffsetDateTime closedAt;

    protected MarketOffer() {
    }

    public MarketOffer(String id, String worldId, String sellerAccountId, Resource resource, long price, long units,
            OffsetDateTime at) {
        this.id = id;
        this.worldId = worldId;
        this.sellerAccountId = sellerAccountId;
        this.resource = resource;
        this.price = price;
        this.units = units;
        this.unitsLeft = units;
        this.status = Status.ABERTA;
        this.createdAt = at;
    }

    /** Tira {@code amount} unidades; fecha como VENDIDA quando acaba. */
    public void sell(long amount, OffsetDateTime at) {
        if (amount <= 0 || amount > unitsLeft) {
            throw new IllegalArgumentException("Quantidade inválida");
        }
        unitsLeft -= amount;
        if (unitsLeft == 0) {
            status = Status.VENDIDA;
            closedAt = at;
        }
    }

    public void cancel(OffsetDateTime at) {
        status = Status.CANCELADA;
        closedAt = at;
    }

    public boolean isOpen() {
        return status == Status.ABERTA;
    }

    public String getId() {
        return id;
    }

    public String getWorldId() {
        return worldId;
    }

    public String getSellerAccountId() {
        return sellerAccountId;
    }

    public Resource getResource() {
        return resource;
    }

    public long getPrice() {
        return price;
    }

    public long getUnits() {
        return units;
    }

    public long getUnitsLeft() {
        return unitsLeft;
    }

    public Status getStatus() {
        return status;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getClosedAt() {
        return closedAt;
    }
}
