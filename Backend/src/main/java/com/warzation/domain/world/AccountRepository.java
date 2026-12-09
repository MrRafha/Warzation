package com.warzation.domain.world;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountRepository extends JpaRepository<Account, String> {

    /** Bloqueia a conta, serializando entradas e saídas de mundo da mesma conta. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Account a where a.id = :id")
    Optional<Account> findByIdForUpdate(@Param("id") String id);

    java.util.List<Account> findByBannedAtIsNotNullOrderByBannedAtDesc();

    Optional<Account> findByEmail(String email);

    boolean existsByEmail(String email);

    boolean existsByNameIgnoreCase(String name);
}
