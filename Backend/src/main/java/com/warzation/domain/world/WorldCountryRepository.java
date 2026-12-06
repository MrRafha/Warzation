package com.warzation.domain.world;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorldCountryRepository extends JpaRepository<WorldCountry, WorldKey> {

    List<WorldCountry> findByWorldId(String worldId);
}
