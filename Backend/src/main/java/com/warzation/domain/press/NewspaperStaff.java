package com.warzation.domain.press;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.OffsetDateTime;

/** Membro da equipe de um jornal; o dono também tem a sua linha. */
@Entity
@Table(name = "newspaper_staff")
@IdClass(NewspaperStaff.Key.class)
public class NewspaperStaff {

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

    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private NewspaperRole role;

    @Column(name = "joined_at", nullable = false)
    private OffsetDateTime joinedAt;

    /** Último texto publicado em nome do jornal; apagar o texto não devolve a vez. */
    @Column(name = "published_at")
    private OffsetDateTime publishedAt;

    protected NewspaperStaff() {
    }

    public NewspaperStaff(String newspaperId, String accountId, String worldId, NewspaperRole role,
            OffsetDateTime at) {
        this.newspaperId = newspaperId;
        this.accountId = accountId;
        this.worldId = worldId;
        this.role = role;
        this.joinedAt = at;
    }

    public void published(OffsetDateTime at) {
        this.publishedAt = at;
    }

    public String getNewspaperId() {
        return newspaperId;
    }

    public String getAccountId() {
        return accountId;
    }

    public String getWorldId() {
        return worldId;
    }

    public NewspaperRole getRole() {
        return role;
    }

    public OffsetDateTime getJoinedAt() {
        return joinedAt;
    }

    public OffsetDateTime getPublishedAt() {
        return publishedAt;
    }
}
