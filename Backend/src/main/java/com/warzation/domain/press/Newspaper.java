package com.warzation.domain.press;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/** Jornal de um jogador (Docs/01, seção 10). */
@Entity
@Table(name = "newspapers")
public class Newspaper {

    /** Idioma dos jornais que publicam em qualquer idioma. */
    public static final String GENERAL = "GERAL";

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Column(name = "owner_account_id", nullable = false, length = 50)
    private String ownerAccountId;

    @Column(name = "name", nullable = false, length = 60)
    private String name;

    @Column(name = "slogan", length = 150)
    private String slogan;

    @Column(name = "language", nullable = false, length = 5)
    private String language;

    /** Sede: a província onde o jornal foi criado. */
    @Column(name = "province_id", nullable = false, length = 50)
    private String provinceId;

    @Column(name = "treasury", nullable = false)
    private long treasury;

    @Column(name = "headline_article_id", length = 36)
    private String headlineArticleId;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "closed_at")
    private OffsetDateTime closedAt;

    protected Newspaper() {
    }

    public Newspaper(String id, String worldId, String ownerAccountId, String name, String slogan, String language,
            String provinceId, OffsetDateTime at) {
        this.id = id;
        this.worldId = worldId;
        this.ownerAccountId = ownerAccountId;
        this.name = name;
        this.slogan = slogan;
        this.language = language;
        this.provinceId = provinceId;
        this.createdAt = at;
    }

    public void headline(String articleId) {
        this.headlineArticleId = articleId;
    }

    public void close(OffsetDateTime at) {
        this.closedAt = at;
    }

    public boolean isOpen() {
        return closedAt == null;
    }

    /** Tira todo o caixa; devolve quanto havia. */
    public long empty() {
        long all = treasury;
        treasury = 0;
        return all;
    }

    public boolean writesIn(String code) {
        return GENERAL.equals(language) || language.equals(code);
    }

    public String getId() {
        return id;
    }

    public String getWorldId() {
        return worldId;
    }

    public String getOwnerAccountId() {
        return ownerAccountId;
    }

    public String getName() {
        return name;
    }

    public String getSlogan() {
        return slogan;
    }

    public String getLanguage() {
        return language;
    }

    public String getProvinceId() {
        return provinceId;
    }

    public long getTreasury() {
        return treasury;
    }

    public String getHeadlineArticleId() {
        return headlineArticleId;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getClosedAt() {
        return closedAt;
    }
}
