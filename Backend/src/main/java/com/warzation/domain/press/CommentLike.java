package com.warzation.domain.press;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;

/** Curtida num comentário: uma por jogador, sem desfazer. */
@Entity
@Table(name = "comment_likes")
@IdClass(CommentLike.Key.class)
public class CommentLike {

    public record Key(String commentId, String accountId) implements Serializable {
        public Key() {
            this(null, null);
        }
    }

    @Id
    @Column(name = "comment_id", nullable = false, length = 36)
    private String commentId;

    @Id
    @Column(name = "account_id", nullable = false, length = 50)
    private String accountId;

    protected CommentLike() {
    }

    public CommentLike(String commentId, String accountId) {
        this.commentId = commentId;
        this.accountId = accountId;
    }

    public String getCommentId() {
        return commentId;
    }
}
