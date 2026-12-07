package com.warzation.domain.chat;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/**
 * Mensagem privada entre jogadores do mundo (Docs/01, seção 12). A mensagem
 * de Estado vira uma cópia para cada cidadão, com {@code stateCountryId}.
 */
@Entity
@Table(name = "private_messages")
public class PrivateMessage {

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Column(name = "sender_account_id", nullable = false, length = 50)
    private String senderAccountId;

    @Column(name = "recipient_account_id", nullable = false, length = 50)
    private String recipientAccountId;

    @Column(name = "state_country_id", length = 10)
    private String stateCountryId;

    @Column(name = "body", nullable = false, length = 1000)
    private String body;

    @Column(name = "sent_at", nullable = false)
    private OffsetDateTime sentAt;

    @Column(name = "read_at")
    private OffsetDateTime readAt;

    protected PrivateMessage() {
    }

    public PrivateMessage(String id, String worldId, String senderAccountId, String recipientAccountId,
            String stateCountryId, String body, OffsetDateTime sentAt) {
        this.id = id;
        this.worldId = worldId;
        this.senderAccountId = senderAccountId;
        this.recipientAccountId = recipientAccountId;
        this.stateCountryId = stateCountryId;
        this.body = body;
        this.sentAt = sentAt;
    }

    public void read(OffsetDateTime at) {
        if (readAt == null) {
            readAt = at;
        }
    }

    public String getId() {
        return id;
    }

    public String getSenderAccountId() {
        return senderAccountId;
    }

    public String getRecipientAccountId() {
        return recipientAccountId;
    }

    public String getStateCountryId() {
        return stateCountryId;
    }

    public String getBody() {
        return body;
    }

    public OffsetDateTime getSentAt() {
        return sentAt;
    }

    public OffsetDateTime getReadAt() {
        return readAt;
    }
}
