package com.warzation.domain.military;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WarRepository extends JpaRepository<War, String> {

    List<War> findByWorldIdAndClosedAtIsNullOrderByEndsAt(String worldId);

    List<War> findTop10ByWorldIdAndClosedAtIsNotNullOrderByClosedAtDesc(String worldId);

    List<War> findTop10ByWorldIdAndKindAndClosedAtIsNotNullOrderByClosedAtDesc(String worldId, War.Kind kind);

    List<War> findTop10ByWorldIdAndKindInAndClosedAtIsNotNullOrderByClosedAtDesc(String worldId,
            java.util.Collection<War.Kind> kinds);

    java.util.Optional<War> findFirstByWorldIdAndKindAndTargetProvinceIdOrderByDeclaredAtDesc(String worldId,
            War.Kind kind, String targetProvinceId);

    java.util.Optional<War> findFirstByWorldIdAndKindAndAttackerCountryIdOrderByDeclaredAtDesc(String worldId,
            War.Kind kind, String attackerCountryId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from War w where w.id = :id")
    Optional<War> findByIdForUpdate(@Param("id") String id);
}
