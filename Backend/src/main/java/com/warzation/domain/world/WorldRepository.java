package com.warzation.domain.world;

import jakarta.persistence.LockModeType;
import java.time.OffsetDateTime;
import java.util.Collection;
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

    /** Mundos em andamento com a virada do dia vencida (ou ainda sem agenda). */
    @Query("""
            select w.id from World w
            where w.status in :statuses and (w.nextDayAt is null or w.nextDayAt <= :now)
            order by w.id""")
    List<String> findIdsWithDayDue(@Param("statuses") Collection<WorldStatus> statuses,
            @Param("now") OffsetDateTime now);

    @Query("select w.id from World w where w.status in :statuses order by w.id")
    List<String> findIdsByStatusIn(@Param("statuses") Collection<WorldStatus> statuses);
}
