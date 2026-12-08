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

    /** Eventos de um tipo feitos pelo jogador, do mais novo ao mais antigo (históricos do perfil). */
    List<WorldEvent> findByWorldIdAndAccountIdAndEventTypeOrderBySeqDesc(String worldId, String accountId,
            String eventType);

    /** Eventos destes tipos no mundo, do mais novo ao mais antigo (histórico de partidos do perfil). */
    List<WorldEvent> findByWorldIdAndEventTypeInOrderBySeqDesc(String worldId, java.util.Collection<String> types);

    /** Os mais novos destes tipos, até o tamanho da página (notícias do Início). */
    List<WorldEvent> findByWorldIdAndEventTypeInOrderBySeqDesc(String worldId, java.util.Collection<String> types,
            org.springframework.data.domain.Pageable page);

    @Query("select coalesce(max(e.seq), 0) from WorldEvent e where e.worldId = :worldId")
    long lastSeq(@Param("worldId") String worldId);
}
