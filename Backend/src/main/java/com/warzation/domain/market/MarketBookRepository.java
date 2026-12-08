package com.warzation.domain.market;

import com.warzation.domain.economy.Resource;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MarketBookRepository extends JpaRepository<MarketBook, MarketBook.Key> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from MarketBook b where b.worldId = :worldId and b.resource = :resource")
    Optional<MarketBook> findForUpdate(@Param("worldId") String worldId, @Param("resource") Resource resource);
}
