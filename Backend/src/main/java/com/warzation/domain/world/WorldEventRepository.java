package com.warzation.domain.world;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WorldEventRepository extends JpaRepository<WorldEvent, UUID> {

    List<WorldEvent> findByWorldIdOrderBySeqAsc(String worldId);

    /** Quantas vezes o jogador fez algo desde um instante (missões e tarefas de início). */
    long countByWorldIdAndAccountIdAndEventTypeAndOccurredAtGreaterThanEqual(String worldId, String accountId,
            String eventType, java.time.OffsetDateTime since);

    @Query("select coalesce(max(e.seq), 0) from WorldEvent e where e.worldId = :worldId")
    long lastSeq(@Param("worldId") String worldId);
}
