package com.warzation.domain.market;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuctionClockRepository extends JpaRepository<AuctionClock, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from AuctionClock c where c.worldId = :worldId")
    Optional<AuctionClock> findForUpdate(@Param("worldId") String worldId);
}
