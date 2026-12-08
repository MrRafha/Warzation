package com.warzation.domain.politics;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ParliamentSeatRepository extends JpaRepository<ParliamentSeat, ParliamentSeat.Key> {

    List<ParliamentSeat> findByWorldIdAndCountryIdOrderBySeatNo(String worldId, String countryId);

    /** Cadeiras ocupadas pelo jogador (perfil público). */
    List<ParliamentSeat> findByWorldIdAndAccountId(String worldId, String accountId);
}
