package com.warzation.domain.account;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PasswordResetRequestRepository extends JpaRepository<PasswordResetRequest, String> {

    List<PasswordResetRequest> findByHandledAtIsNullOrderByRequestedAtAsc();

    List<PasswordResetRequest> findByAccountIdAndHandledAtIsNull(String accountId);
}
