package com.warzation.domain.press;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ArticleCommentRepository extends JpaRepository<ArticleComment, String> {

    List<ArticleComment> findByArticleIdOrderByCreatedAt(String articleId);

    void deleteByArticleId(String articleId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ArticleComment c where c.id = :id")
    Optional<ArticleComment> findByIdForUpdate(@Param("id") String id);
}
