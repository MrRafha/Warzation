package com.warzation.domain.politics;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FoundingElectionRepository extends JpaRepository<FoundingElection, String> {

    Optional<FoundingElection> findFirstByWorldIdAndCountryIdAndClosedAtIsNull(String worldId, String countryId);

    Optional<FoundingElection> findFirstByWorldIdAndProvinceIdAndClosedAtIsNull(String worldId, String provinceId);
}
