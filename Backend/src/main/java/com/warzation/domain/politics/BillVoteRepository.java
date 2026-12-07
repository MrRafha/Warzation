package com.warzation.domain.politics;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BillVoteRepository extends JpaRepository<BillVote, BillVote.Key> {

    List<BillVote> findByBillIdIn(Collection<String> billIds);

    List<BillVote> findByBillId(String billId);
}
