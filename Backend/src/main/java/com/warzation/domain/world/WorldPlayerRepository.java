package com.warzation.domain.world;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WorldPlayerRepository extends JpaRepository<WorldPlayer, WorldPlayerKey> {

    /** Jogadores ativos (que não saíram), por ordem de entrada. */
    @Query("select p from WorldPlayer p where p.worldId = :worldId and p.leftAt is null order by p.joinedAt")
    List<WorldPlayer> findActive(@Param("worldId") String worldId);

    @Query("select count(p) from WorldPlayer p where p.worldId = :worldId and p.leftAt is null")
    long countActive(@Param("worldId") String worldId);
}
