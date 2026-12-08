package com.warzation.domain.press;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/** Artigo pessoal (Docs/01, seção 10). */
@Entity
@Table(name = "articles")
public class Article {

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Column(name = "author_account_id", nullable = false, length = 50)
    private String authorAccountId;

    @Column(name = "language", nullable = false, length = 5)
    private String language;

    @Column(name = "title", nullable = false, length = 120)
    private String title;

    @Column(name = "body", nullable = false, columnDefinition = "TEXT")
    private String body;

    /** Soma dos pesos: gostei soma, não gostei tira. */
    @Column(name = "score", nullable = false)
    private long score;

    @Column(name = "likes", nullable = false)
    private int likes;

    @Column(name = "dislikes", nullable = false)
    private int dislikes;

    @Column(name = "comments", nullable = false)
    private int comments;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "edited_at")
    private OffsetDateTime editedAt;

    /** Partido em nome do qual o porta-voz publicou; nulo nos outros. */
    @Column(name = "party_id", length = 36)
    private String partyId;

    /** Jornal em nome do qual foi publicado; nulo no artigo pessoal. */
    @Column(name = "newspaper_id", length = 36)
    private String newspaperId;

    /** Diamantes do prêmio diário; nulo se não ganhou. */
    @Column(name = "prize")
    private Integer prize;

    protected Article() {
    }

    public Article(String id, String worldId, String authorAccountId, String language, String title, String body,
            OffsetDateTime at) {
        this.id = id;
        this.worldId = worldId;
        this.authorAccountId = authorAccountId;
        this.language = language;
        this.title = title;
        this.body = body;
        this.createdAt = at;
    }

    public Article inNewspaper(String newspaperId) {
        this.newspaperId = newspaperId;
        return this;
    }

    public String getNewspaperId() {
        return newspaperId;
    }

    public Article inParty(String partyId) {
        this.partyId = partyId;
        return this;
    }

    public String getPartyId() {
        return partyId;
    }

    /** Artigo pessoal: nem de jornal nem de partido; só ele mexe na reputação e conta na recarga. */
    public boolean isPersonal() {
        return newspaperId == null && partyId == null;
    }

    public void edit(String title, String body, OffsetDateTime at) {
        this.title = title;
        this.body = body;
        this.editedAt = at;
    }

    public void vote(boolean up, int weight) {
        if (up) {
            likes++;
            score += weight;
        } else {
            dislikes++;
            score -= weight;
        }
    }

    public void commented() {
        comments++;
    }

    public void award(int diamonds) {
        this.prize = diamonds;
    }

    public String getId() {
        return id;
    }

    public String getWorldId() {
        return worldId;
    }

    public String getAuthorAccountId() {
        return authorAccountId;
    }

    public String getLanguage() {
        return language;
    }

    public String getTitle() {
        return title;
    }

    public String getBody() {
        return body;
    }

    public long getScore() {
        return score;
    }

    public int getLikes() {
        return likes;
    }

    public int getDislikes() {
        return dislikes;
    }

    public int getComments() {
        return comments;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getEditedAt() {
        return editedAt;
    }

    public Integer getPrize() {
        return prize;
    }
}
