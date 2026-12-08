package com.warzation.domain.press;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ArticleVoteRepository extends JpaRepository<ArticleVote, ArticleVote.Key> {

    List<ArticleVote> findByAccountIdAndArticleIdIn(String accountId, Collection<String> articleIds);

    void deleteByArticleId(String articleId);
}
