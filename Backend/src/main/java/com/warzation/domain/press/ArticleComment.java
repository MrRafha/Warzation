package com.warzation.domain.press;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/** Comentário num artigo; pode responder a outro comentário. */
@Entity
@Table(name = "article_comments")
public class ArticleComment {

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "article_id", nullable = false, length = 36)
    private String articleId;

    @Column(name = "author_account_id", nullable = false, length = 50)
    private String authorAccountId;

    @Column(name = "parent_id", length = 36)
    private String parentId;

    @Column(name = "body", nullable = false, length = 1000)
    private String body;

    @Column(name = "likes", nullable = false)
    private int likes;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected ArticleComment() {
    }

    public ArticleComment(String id, String articleId, String authorAccountId, String parentId, String body,
            OffsetDateTime at) {
        this.id = id;
        this.articleId = articleId;
        this.authorAccountId = authorAccountId;
        this.parentId = parentId;
        this.body = body;
        this.createdAt = at;
    }

    public void liked() {
        likes++;
    }

    public String getId() {
        return id;
    }

    public String getArticleId() {
        return articleId;
    }

    public String getAuthorAccountId() {
        return authorAccountId;
    }

    public String getParentId() {
        return parentId;
    }

    public String getBody() {
        return body;
    }

    public int getLikes() {
        return likes;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
