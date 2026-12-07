package com.warzation.domain.world;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WorldProvinceRepository extends JpaRepository<WorldProvince, WorldKey> {

    List<WorldProvince> findByWorldId(String worldId);

    /** Bloqueia a província: a cota diária é dividida entre todos que trabalham nela. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from WorldProvince p where p.worldId = :worldId and p.id = :id")
    Optional<WorldProvince> findByIdForUpdate(@Param("worldId") String worldId, @Param("id") String id);
}
