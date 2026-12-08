package com.warzation.domain.press;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NewspaperRepository extends JpaRepository<Newspaper, String> {

    List<Newspaper> findByWorldIdAndClosedAtIsNull(String worldId);

    Optional<Newspaper> findFirstByWorldIdAndOwnerAccountIdAndClosedAtIsNull(String worldId, String ownerAccountId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from Newspaper n where n.id = :id")
    Optional<Newspaper> findByIdForUpdate(@Param("id") String id);
}
