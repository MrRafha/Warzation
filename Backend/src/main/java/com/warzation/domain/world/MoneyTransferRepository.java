package com.warzation.domain.world;

import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MoneyTransferRepository extends JpaRepository<MoneyTransfer, String> {

    @Query("select t from MoneyTransfer t where t.worldId = :worldId and t.sentAt >= :from"
            + " and (t.fromAccountId = :accountId or t.toAccountId = :accountId) order by t.sentAt desc")
    List<MoneyTransfer> history(@Param("worldId") String worldId, @Param("accountId") String accountId,
            @Param("from") OffsetDateTime from);
}
