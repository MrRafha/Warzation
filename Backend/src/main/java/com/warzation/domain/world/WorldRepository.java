package com.warzation.domain.world;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WorldRepository extends JpaRepository<World, String> {

    /** Bloqueia o mundo, serializando entradas concorrentes (vagas). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from World w where w.id = :id")
    Optional<World> findByIdForUpdate(@Param("id") String id);

    List<World> findAllByOrderByCreatedAtDesc();

    List<World> findByStatusOrderByCreatedAtDesc(WorldStatus status);
}
