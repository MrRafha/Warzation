package com.warzation.domain.politics;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmbargoRepository extends JpaRepository<Embargo, Embargo.Key> {

    List<Embargo> findByWorldIdAndCountryIdOrderByImposedAt(String worldId, String countryId);

    List<Embargo> findByWorldIdAndTargetCountryIdOrderByImposedAt(String worldId, String targetCountryId);

    void deleteByWorldIdAndCountryId(String worldId, String countryId);

    void deleteByWorldIdAndTargetCountryId(String worldId, String targetCountryId);
}
