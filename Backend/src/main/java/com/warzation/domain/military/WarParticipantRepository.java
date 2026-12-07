package com.warzation.domain.military;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WarParticipantRepository extends JpaRepository<WarParticipant, WarParticipant.Key> {

    List<WarParticipant> findByWarIdOrderByDamageDesc(String warId);

    List<WarParticipant> findByAccountIdAndWarIdIn(String accountId, java.util.Collection<String> warIds);
}
