package com.warzation.domain.politics;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VisaRepository extends JpaRepository<Visa, Visa.Key> {

    List<Visa> findByWorldIdAndAccountIdAndStatusOrderByDecidedAt(String worldId, String accountId,
            Visa.Status status);

    List<Visa> findByWorldIdAndCountryIdAndStatusInOrderByRequestedAt(String worldId, String countryId,
            List<Visa.Status> statuses);
}
