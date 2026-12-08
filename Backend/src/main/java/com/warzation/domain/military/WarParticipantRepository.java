package com.warzation.domain.military;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WarParticipantRepository extends JpaRepository<WarParticipant, WarParticipant.Key> {

    List<WarParticipant> findByWarIdOrderByDamageDesc(String warId);

    /** Golpes do jogador numa guerra de verdade (fora da operação militar) desde um instante. */
    @org.springframework.data.jpa.repository.Query("select count(p) from WarParticipant p, War w"
            + " where w.id = p.warId and w.worldId = :worldId and p.accountId = :accountId"
            + " and w.kind <> com.warzation.domain.military.War.Kind.OPERACAO and p.lastHitAt >= :since")
    long countRealWarHitsSince(@org.springframework.data.repository.query.Param("worldId") String worldId,
            @org.springframework.data.repository.query.Param("accountId") String accountId,
            @org.springframework.data.repository.query.Param("since") java.time.OffsetDateTime since);

    List<WarParticipant> findByAccountIdAndWarIdIn(String accountId, java.util.Collection<String> warIds);
}
