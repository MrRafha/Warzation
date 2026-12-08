package com.warzation.domain.press;

import jakarta.persistence.LockModeType;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ArticleRepository extends JpaRepository<Article, String> {

    /** Recentes: do mais novo ao mais velho, num idioma ou em todos ({@code language} nulo). */
    @Query("select a from Article a where a.worldId = :worldId and (:language is null or a.language = :language)"
            + " order by a.createdAt desc, a.id desc")
    List<Article> recent(@Param("worldId") String worldId, @Param("language") String language, Pageable page);

    /** Em alta: os de maior pontuação entre os que ainda recebem votos. */
    @Query("select a from Article a where a.worldId = :worldId and (:language is null or a.language = :language)"
            + " and a.createdAt >= :since order by a.score desc, a.createdAt asc, a.id asc")
    List<Article> top(@Param("worldId") String worldId, @Param("language") String language,
            @Param("since") OffsetDateTime since, Pageable page);

    /** Artigos publicados pelo jogador (perfil). */
    long countByWorldIdAndAuthorAccountId(String worldId, String authorAccountId);

    List<Article> findByWorldIdAndAuthorAccountIdOrderByCreatedAtDesc(String worldId, String authorAccountId,
            Pageable page);

    /** Último artigo pessoal: é dele que conta a recarga. */
    Optional<Article> findFirstByWorldIdAndAuthorAccountIdAndNewspaperIdIsNullAndPartyIdIsNullOrderByCreatedAtDesc(
            String worldId, String authorAccountId);

    long countByPartyIdAndCreatedAtGreaterThanEqual(String partyId, java.time.OffsetDateTime since);

    Optional<Article> findFirstByPartyIdOrderByCreatedAtDesc(String partyId);

    List<Article> findByNewspaperIdOrderByCreatedAtDesc(String newspaperId, Pageable page);

    long countByNewspaperId(String newspaperId);

    boolean existsByWorldIdAndAuthorAccountIdAndCreatedAtGreaterThanEqual(String worldId, String authorAccountId,
            java.time.OffsetDateTime since);

    /** Os do dia que acabou, para o prêmio. */
    List<Article> findByWorldIdAndCreatedAtGreaterThanEqualAndCreatedAtLessThanAndPrizeIsNull(String worldId,
            OffsetDateTime from, OffsetDateTime to);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Article a where a.id = :id")
    Optional<Article> findByIdForUpdate(@Param("id") String id);

    /** Os mais recentes do mundo, em todos os idiomas (moderação do admin). */
    List<Article> findByWorldIdOrderByCreatedAtDesc(String worldId, Pageable page);
}
