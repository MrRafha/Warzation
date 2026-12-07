package com.warzation.domain.politics;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FoundingVoteRepository extends JpaRepository<FoundingVote, FoundingVote.Key> {

    List<FoundingVote> findByElectionId(String electionId);
}
