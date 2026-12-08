package com.warzation.domain.chat;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, String> {

    /** As mais recentes primeiro, sem as apagadas. */
    @Query("select m from ChatMessage m where m.worldId = :worldId and m.countryId = :countryId"
            + " and m.removedAt is null order by m.postedAt desc, m.id desc")
    List<ChatMessage> latest(@Param("worldId") String worldId, @Param("countryId") String countryId,
            Pageable page);

    Optional<ChatMessage> findFirstByWorldIdAndCountryIdAndAuthorAccountIdOrderByPostedAtDesc(String worldId,
            String countryId, String authorAccountId);

    /** As mais recentes do mundo todo, sem as apagadas (moderação do admin). */
    List<ChatMessage> findByWorldIdAndRemovedAtIsNullOrderByPostedAtDesc(String worldId, Pageable page);
}
