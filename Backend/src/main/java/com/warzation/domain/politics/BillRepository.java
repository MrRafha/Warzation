package com.warzation.domain.politics;

import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BillRepository extends JpaRepository<Bill, String> {

    /** Projetos abertos cuja votação já venceu até {@code until}, na ordem do fim. */
    @Query("select b from Bill b where b.worldId = :worldId and b.countryId = :countryId"
            + " and b.status = com.warzation.domain.politics.Bill.Status.ABERTO and b.endsAt <= :until"
            + " order by b.endsAt, b.proposedAt")
    List<Bill> findDue(@Param("worldId") String worldId, @Param("countryId") String countryId,
            @Param("until") OffsetDateTime until);

    boolean existsByWorldIdAndCountryIdAndKindAndReturnedAtAfter(String worldId, String countryId, BillKind kind,
            java.time.OffsetDateTime after);

    List<Bill> findByWorldIdAndCountryIdAndStatusOrderByEndsAt(String worldId, String countryId, Bill.Status status);

    List<Bill> findByWorldIdAndStatus(String worldId, Bill.Status status);

    List<Bill> findTop20ByWorldIdAndCountryIdAndStatusNotOrderByClosedAtDesc(String worldId, String countryId,
            Bill.Status status);

    long countByWorldIdAndCountryIdAndProposerAccountIdAndProposedAtAfter(String worldId, String countryId,
            String proposerAccountId, OffsetDateTime after);
}
