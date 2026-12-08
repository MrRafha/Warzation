package com.warzation.domain.market;

import com.warzation.domain.economy.Resource;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MarketSaleRepository extends JpaRepository<MarketSale, String> {

    /** Vendas no intervalo (início inclusivo, fim exclusivo). */
    List<MarketSale> findByWorldIdAndResourceAndSoldAtGreaterThanEqualAndSoldAtLessThan(String worldId,
            Resource resource, OffsetDateTime from, OffsetDateTime to);
}
