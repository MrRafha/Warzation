package com.warzation.domain.politics;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ElectionCandidateRepository extends JpaRepository<ElectionCandidate, ElectionCandidate.Key> {

    List<ElectionCandidate> findByElectionId(String electionId);
}
