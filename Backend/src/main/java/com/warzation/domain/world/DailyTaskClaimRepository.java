package com.warzation.domain.world;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DailyTaskClaimRepository extends JpaRepository<DailyTaskClaim, DailyTaskClaim.Key> {

    List<DailyTaskClaim> findByWorldIdAndAccountIdAndDay(String worldId, String accountId, LocalDate day);
}
