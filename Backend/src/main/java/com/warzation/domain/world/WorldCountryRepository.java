package com.warzation.domain.world;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorldCountryRepository extends JpaRepository<WorldCountry, WorldKey> {

    List<WorldCountry> findByWorldId(String worldId);

    /** Bloqueia o país: a resolução das eleições dele acontece uma vez só. */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query(
            "select c from WorldCountry c where c.worldId = :worldId and c.id = :id")
    java.util.Optional<WorldCountry> findByIdForUpdate(
            @org.springframework.data.repository.query.Param("worldId") String worldId,
            @org.springframework.data.repository.query.Param("id") String id);
}
