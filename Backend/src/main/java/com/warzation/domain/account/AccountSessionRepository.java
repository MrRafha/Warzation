package com.warzation.domain.account;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountSessionRepository extends JpaRepository<AccountSession, String> {

    /** Sai de todos os aparelhos (troca de senha pelo admin). */
    @Modifying
    @Query("delete from AccountSession s where s.accountId = :accountId")
    int deleteByAccountId(@Param("accountId") String accountId);

    @Modifying
    @Query("delete from AccountSession s where s.expiresAt <= :now")
    int deleteExpired(@Param("now") java.time.OffsetDateTime now);
}
