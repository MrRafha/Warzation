package com.warzation.domain.chat;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/** Mensagem do chat do país (Docs/01, seção 12). Apagada pela moderação, some da lista mas fica guardada. */
@Entity
@Table(name = "chat_messages")
public class ChatMessage {

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Column(name = "country_id", nullable = false, length = 10)
    private String countryId;

    @Column(name = "author_account_id", nullable = false, length = 50)
    private String authorAccountId;

    @Column(name = "body", nullable = false, length = 1000)
    private String body;

    @Column(name = "posted_at", nullable = false)
    private OffsetDateTime postedAt;

    @Column(name = "removed_at")
    private OffsetDateTime removedAt;

    @Column(name = "removed_by", length = 50)
    private String removedBy;

    protected ChatMessage() {
    }

    public ChatMessage(String id, String worldId, String countryId, String authorAccountId, String body,
            OffsetDateTime postedAt) {
        this.id = id;
        this.worldId = worldId;
        this.countryId = countryId;
        this.authorAccountId = authorAccountId;
        this.body = body;
        this.postedAt = postedAt;
    }

    public void remove(String by, OffsetDateTime at) {
        this.removedBy = by;
        this.removedAt = at;
    }

    public boolean isRemoved() {
        return removedAt != null;
    }

    public String getId() {
        return id;
    }

    public String getWorldId() {
        return worldId;
    }

    public String getCountryId() {
        return countryId;
    }

    public String getAuthorAccountId() {
        return authorAccountId;
    }

    public String getBody() {
        return body;
    }

    public OffsetDateTime getPostedAt() {
        return postedAt;
    }
}
