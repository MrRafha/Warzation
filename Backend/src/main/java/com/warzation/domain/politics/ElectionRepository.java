package com.warzation.domain.politics;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ElectionRepository extends JpaRepository<Election, String> {

    /** Eleições do país, da mais recente para a mais antiga. */
    List<Election> findByWorldIdAndCountryIdOrderByVotingStartsAtDesc(String worldId, String countryId);

    Optional<Election> findFirstByWorldIdAndCountryIdAndClosedAtIsNullOrderByVotingStartsAt(String worldId,
            String countryId);

    Optional<Election> findFirstByWorldIdAndCountryIdAndClosedAtIsNotNullOrderByVotingStartsAtDesc(String worldId,
            String countryId);
}
