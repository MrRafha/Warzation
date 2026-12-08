package com.warzation.domain.world;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorldCountryRepository extends JpaRepository<WorldCountry, WorldKey> {

    List<WorldCountry> findByWorldId(String worldId);

    /** Se o jogador é chefe de Estado de algum país do mundo (insígnia Chefe de Estado). */
    boolean existsByWorldIdAndHeadAccountId(String worldId, String headAccountId);

    /** Soma ao tesouro do país sem carregar a entidade (imposto do turno). */
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query(
            "update WorldCountry c set c.treasury = c.treasury + :amount where c.worldId = :worldId and c.id = :id")
    int addTreasury(@org.springframework.data.repository.query.Param("worldId") String worldId,
            @org.springframework.data.repository.query.Param("id") String id,
            @org.springframework.data.repository.query.Param("amount") long amount);

    /** Bloqueia o país: a resolução das eleições dele acontece uma vez só. */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query(
            "select c from WorldCountry c where c.worldId = :worldId and c.id = :id")
    java.util.Optional<WorldCountry> findByIdForUpdate(
            @org.springframework.data.repository.query.Param("worldId") String worldId,
            @org.springframework.data.repository.query.Param("id") String id);
}
