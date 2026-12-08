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

    /** Preço do anúncio por 24 horas, fixado pelo dono. */
    @Column(name = "ad_price", nullable = false)
    private long adPrice;

    @Column(name = "ads_paused", nullable = false)
    private boolean adsPaused;

    @Column(name = "moved_at")
    private OffsetDateTime movedAt;

    @Column(name = "salary_chief", nullable = false)
    private long salaryChief;

    @Column(name = "salary_editor", nullable = false)
    private long salaryEditor;

    @Column(name = "salary_columnist", nullable = false)
    private long salaryColumnist;

    @Column(name = "salary_reporter", nullable = false)
    private long salaryReporter;

    @Column(name = "salary_owner", nullable = false)
    private long salaryOwner;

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
        this.adPrice = 10_000;
    }

    public void adPolicy(long price, boolean paused) {
        this.adPrice = price;
        this.adsPaused = paused;
    }

    public void deposit(long amount) {
        this.treasury += amount;
    }

    /** Tira do caixa; devolve false se não há o bastante. */
    public boolean withdraw(long amount) {
        if (amount > treasury) {
            return false;
        }
        treasury -= amount;
        return true;
    }

    public void moveTo(String provinceId, OffsetDateTime at) {
        this.provinceId = provinceId;
        this.movedAt = at;
    }

    public long salaryOf(NewspaperRole role) {
        return switch (role) {
            case EDITOR_CHEFE -> salaryChief;
            case EDITOR -> salaryEditor;
            case COLUNISTA -> salaryColumnist;
            case REPORTER -> salaryReporter;
            case DONO -> salaryOwner;
        };
    }

    public void salary(NewspaperRole role, long amount) {
        switch (role) {
            case EDITOR_CHEFE -> salaryChief = amount;
            case EDITOR -> salaryEditor = amount;
            case COLUNISTA -> salaryColumnist = amount;
            case REPORTER -> salaryReporter = amount;
            case DONO -> salaryOwner = amount;
        }
    }

    public long getAdPrice() {
        return adPrice;
    }

    public boolean isAdsPaused() {
        return adsPaused;
    }

    public OffsetDateTime getMovedAt() {
        return movedAt;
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
