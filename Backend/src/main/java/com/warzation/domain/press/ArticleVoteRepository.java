package com.warzation.domain.press;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ArticleVoteRepository extends JpaRepository<ArticleVote, ArticleVote.Key> {

    List<ArticleVote> findByAccountIdAndArticleIdIn(String accountId, Collection<String> articleIds);

    void deleteByArticleId(String articleId);

    /** Autores diferentes de artigos que o jogador curtiu desde um instante (missão "Leitor de imprensa"). */
    @org.springframework.data.jpa.repository.Query("select count(distinct a.authorAccountId) from ArticleVote v,"
            + " Article a where a.id = v.articleId and a.worldId = :worldId and v.accountId = :accountId"
            + " and v.up = true and v.votedAt >= :since and a.authorAccountId <> :accountId"
            + " and length(a.body) >= :minChars")
    long countLikedAuthorsSince(@org.springframework.data.repository.query.Param("worldId") String worldId,
            @org.springframework.data.repository.query.Param("accountId") String accountId,
            @org.springframework.data.repository.query.Param("since") java.time.OffsetDateTime since,
            @org.springframework.data.repository.query.Param("minChars") int minChars);
}
