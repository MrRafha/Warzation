package com.warzation.domain.market;

import com.warzation.domain.economy.Resource;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/** Uma compra no mercado, inteira ou parte de um anúncio. */
@Entity
@Table(name = "market_sales")
public class MarketSale {

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Column(name = "offer_id", nullable = false, length = 36)
    private String offerId;

    @Column(name = "seller_account_id", nullable = false, length = 50)
    private String sellerAccountId;

    @Column(name = "buyer_account_id", nullable = false, length = 50)
    private String buyerAccountId;

    @Enumerated(EnumType.STRING)
    @Column(name = "resource", nullable = false, length = 20)
    private Resource resource;

    @Column(name = "units", nullable = false)
    private long units;

    @Column(name = "price", nullable = false)
    private long price;

    @Column(name = "sold_at", nullable = false)
    private OffsetDateTime soldAt;

    protected MarketSale() {
    }

    public MarketSale(String id, MarketOffer offer, String buyerAccountId, long units, OffsetDateTime at) {
        this.id = id;
        this.worldId = offer.getWorldId();
        this.offerId = offer.getId();
        this.sellerAccountId = offer.getSellerAccountId();
        this.buyerAccountId = buyerAccountId;
        this.resource = offer.getResource();
        this.units = units;
        this.price = offer.getPrice();
        this.soldAt = at;
    }

    public String getId() {
        return id;
    }

    public String getOfferId() {
        return offerId;
    }

    public String getSellerAccountId() {
        return sellerAccountId;
    }

    public String getBuyerAccountId() {
        return buyerAccountId;
    }

    public Resource getResource() {
        return resource;
    }

    public long getUnits() {
        return units;
    }

    public long getPrice() {
        return price;
    }

    public OffsetDateTime getSoldAt() {
        return soldAt;
    }
}
