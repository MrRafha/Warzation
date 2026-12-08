package com.warzation.domain.press;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.OffsetDateTime;

/** Assinatura de um jornal. */
@Entity
@Table(name = "newspaper_subscriptions")
@IdClass(NewspaperSubscription.Key.class)
public class NewspaperSubscription {

    public record Key(String newspaperId, String accountId) implements Serializable {
        public Key() {
            this(null, null);
        }
    }

    @Id
    @Column(name = "newspaper_id", nullable = false, length = 36)
    private String newspaperId;

    @Id
    @Column(name = "account_id", nullable = false, length = 50)
    private String accountId;

    @Column(name = "subscribed_at", nullable = false)
    private OffsetDateTime subscribedAt;

    protected NewspaperSubscription() {
    }

    public NewspaperSubscription(String newspaperId, String accountId, OffsetDateTime at) {
        this.newspaperId = newspaperId;
        this.accountId = accountId;
        this.subscribedAt = at;
    }

    public String getNewspaperId() {
        return newspaperId;
    }
}
