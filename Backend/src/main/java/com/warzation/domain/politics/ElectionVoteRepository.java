package com.warzation.domain.politics;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ElectionVoteRepository extends JpaRepository<ElectionVote, ElectionVote.Key> {

    List<ElectionVote> findByElectionIdOrderByVotedAt(String electionId);
}
