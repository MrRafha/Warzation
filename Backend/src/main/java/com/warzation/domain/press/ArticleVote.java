package com.warzation.domain.press;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.OffsetDateTime;

/** Voto num artigo: um por jogador, sem mudar. */
@Entity
@Table(name = "article_votes")
@IdClass(ArticleVote.Key.class)
public class ArticleVote {

    public record Key(String articleId, String accountId) implements Serializable {
        public Key() {
            this(null, null);
        }
    }

    @Id
    @Column(name = "article_id", nullable = false, length = 36)
    private String articleId;

    @Id
    @Column(name = "account_id", nullable = false, length = 50)
    private String accountId;

    @Column(name = "up", nullable = false)
    private boolean up;

    @Column(name = "weight", nullable = false)
    private int weight;

    @Column(name = "voted_at", nullable = false)
    private OffsetDateTime votedAt;

    protected ArticleVote() {
    }

    public ArticleVote(String articleId, String accountId, boolean up, int weight, OffsetDateTime at) {
        this.articleId = articleId;
        this.accountId = accountId;
        this.up = up;
        this.weight = weight;
        this.votedAt = at;
    }

    public String getArticleId() {
        return articleId;
    }

    public boolean isUp() {
        return up;
    }

    public int getWeight() {
        return weight;
    }
}
