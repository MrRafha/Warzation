package com.warzation.domain.market;

import com.warzation.domain.economy.Resource;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MarketPointRepository extends JpaRepository<MarketPoint, MarketPoint.Key> {

    List<MarketPoint> findByWorldIdAndResourceAndAtGreaterThanEqualOrderByAt(String worldId, Resource resource,
            OffsetDateTime from);
}
