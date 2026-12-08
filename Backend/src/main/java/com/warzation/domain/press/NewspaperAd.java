package com.warzation.domain.press;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/** Anúncio comprado num jornal; dura o tempo pago e não se cancela. */
@Entity
@Table(name = "newspaper_ads")
public class NewspaperAd {

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "newspaper_id", nullable = false, length = 36)
    private String newspaperId;

    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Column(name = "buyer_account_id", nullable = false, length = 50)
    private String buyerAccountId;

    @Column(name = "text", nullable = false, length = 300)
    private String text;

    @Enumerated(EnumType.STRING)
    @Column(name = "link_type", nullable = false, length = 20)
    private AdLink linkType;

    @Column(name = "link_id", nullable = false, length = 50)
    private String linkId;

    @Column(name = "price", nullable = false)
    private long price;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "ends_at", nullable = false)
    private OffsetDateTime endsAt;

    protected NewspaperAd() {
    }

    public NewspaperAd(String id, String newspaperId, String worldId, String buyerAccountId, String text,
            AdLink linkType, String linkId, long price, OffsetDateTime at, OffsetDateTime endsAt) {
        this.id = id;
        this.newspaperId = newspaperId;
        this.worldId = worldId;
        this.buyerAccountId = buyerAccountId;
        this.text = text;
        this.linkType = linkType;
        this.linkId = linkId;
        this.price = price;
        this.createdAt = at;
        this.endsAt = endsAt;
    }

    public String getId() {
        return id;
    }

    public String getNewspaperId() {
        return newspaperId;
    }

    public String getBuyerAccountId() {
        return buyerAccountId;
    }

    public String getText() {
        return text;
    }

    public AdLink getLinkType() {
        return linkType;
    }

    public String getLinkId() {
        return linkId;
    }

    public long getPrice() {
        return price;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getEndsAt() {
        return endsAt;
    }
}
