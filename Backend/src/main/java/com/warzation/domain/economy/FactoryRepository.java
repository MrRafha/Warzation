package com.warzation.domain.economy;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FactoryRepository extends JpaRepository<Factory, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from Factory f where f.id = :id")
    Optional<Factory> findByIdForUpdate(@Param("id") String id);

    /** Dono da fábrica, sem carregar a entidade antes do bloqueio. */
    @Query("select f.ownerAccountId from Factory f where f.id = :id")
    Optional<String> findOwnerId(@Param("id") String id);

    List<Factory> findByWorldIdAndProvinceIdOrderByCreatedAt(String worldId, String provinceId);

    List<Factory> findByWorldIdAndOwnerAccountIdOrderByCreatedAt(String worldId, String ownerAccountId);
}
