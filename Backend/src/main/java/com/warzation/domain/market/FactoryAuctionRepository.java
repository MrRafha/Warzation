package com.warzation.domain.market;

import jakarta.persistence.LockModeType;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FactoryAuctionRepository extends JpaRepository<FactoryAuction, String> {

    List<FactoryAuction> findByWorldIdAndStatusOrderByQueuedAt(String worldId, FactoryAuction.Status status);

    boolean existsByFactoryIdAndStatusIn(String factoryId, Collection<FactoryAuction.Status> statuses);

    boolean existsByFactoryIdAndStatusAndResolvedAtAfter(String factoryId, FactoryAuction.Status status,
            OffsetDateTime since);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from FactoryAuction a where a.id = :id")
    Optional<FactoryAuction> findByIdForUpdate(@Param("id") String id);

    /** Na fila desde antes da abertura, na ordem em que entraram. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from FactoryAuction a where a.worldId = :worldId and a.status = 'FILA'"
            + " and a.queuedAt <= :until order by a.queuedAt, a.id")
    List<FactoryAuction> findQueuedForUpdate(@Param("worldId") String worldId,
            @Param("until") OffsetDateTime until);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from FactoryAuction a where a.worldId = :worldId and a.status = 'ABERTO'"
            + " and a.endsAt <= :now order by a.endsAt, a.id")
    List<FactoryAuction> findDueForUpdate(@Param("worldId") String worldId, @Param("now") OffsetDateTime now);
}
