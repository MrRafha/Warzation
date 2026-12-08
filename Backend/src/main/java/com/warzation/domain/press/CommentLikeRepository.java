package com.warzation.domain.press;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommentLikeRepository extends JpaRepository<CommentLike, CommentLike.Key> {

    List<CommentLike> findByAccountIdAndCommentIdIn(String accountId, Collection<String> commentIds);
}
