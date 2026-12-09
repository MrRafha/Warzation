package com.warzation.domain.world;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/** Foto do jogador, uma por conta (vale em todos os mundos). */
@Entity
@Table(name = "account_photos")
public class AccountPhoto {

    @Id
    @Column(name = "account_id", nullable = false, length = 50)
    private String accountId;

    @Column(name = "content_type", nullable = false, length = 20)
    private String contentType;

    @Column(name = "data", nullable = false)
    private byte[] data;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected AccountPhoto() {
    }

    public AccountPhoto(String accountId) {
        this.accountId = accountId;
    }

    public void replace(String contentType, byte[] data, OffsetDateTime at) {
        this.contentType = contentType;
        this.data = data;
        this.updatedAt = at;
    }

    public String getAccountId() {
        return accountId;
    }

    public String getContentType() {
        return contentType;
    }

    public byte[] getData() {
        return data;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
