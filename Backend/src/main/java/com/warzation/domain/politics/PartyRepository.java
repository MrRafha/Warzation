package com.warzation.domain.politics;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PartyRepository extends JpaRepository<Party, String> {

    /** Bloqueia o partido; nos comandos de partido ele vem antes dos jogadores. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Party p where p.worldId = :worldId and p.id = :id")
    Optional<Party> findByIdForUpdate(@Param("worldId") String worldId, @Param("id") String id);

    Optional<Party> findByWorldIdAndId(String worldId, String id);

    boolean existsByWorldIdAndNameKey(String worldId, String nameKey);

    /** Partidos ativos bloqueados em ordem de id, para a virada do dia. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Party p where p.worldId = :worldId and p.dissolvedAt is null order by p.id")
    List<Party> findActiveForUpdate(@Param("worldId") String worldId);

    @Query("select p from Party p where p.worldId = :worldId and p.dissolvedAt is null order by p.foundedAt")
    List<Party> findActive(@Param("worldId") String worldId);
}
