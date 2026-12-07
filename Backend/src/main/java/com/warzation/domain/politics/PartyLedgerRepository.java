package com.warzation.domain.politics;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PartyLedgerRepository extends JpaRepository<PartyLedgerEntry, String> {

    List<PartyLedgerEntry> findTop50ByPartyIdOrderByAtDesc(String partyId);
}
