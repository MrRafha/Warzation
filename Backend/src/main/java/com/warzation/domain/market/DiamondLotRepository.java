package com.warzation.domain.market;

import jakarta.persistence.LockModeType;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DiamondLotRepository extends JpaRepository<DiamondLot, String> {

    Optional<DiamondLot> findByWorldIdAndStartsAt(String worldId, OffsetDateTime startsAt);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from DiamondLot l where l.id = :id")
    Optional<DiamondLot> findByIdForUpdate(@Param("id") String id);

    /** Lotes vencidos e ainda sem resultado. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from DiamondLot l where l.worldId = :worldId and l.resolvedAt is null and l.endsAt <= :now"
            + " order by l.startsAt")
    List<DiamondLot> findDueForUpdate(@Param("worldId") String worldId, @Param("now") OffsetDateTime now);

    Optional<DiamondLot> findFirstByWorldIdAndResolvedAtIsNotNullAndTopAccountIdIsNotNullOrderByStartsAtDesc(
            String worldId);
}
