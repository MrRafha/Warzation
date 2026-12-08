package com.warzation.domain.world;

import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface XpGainRepository extends JpaRepository<XpGain, String> {

    List<XpGain> findByWorldIdAndAccountIdAndGainedAtGreaterThanEqualOrderByGainedAtDesc(String worldId,
            String accountId, OffsetDateTime since);
}
