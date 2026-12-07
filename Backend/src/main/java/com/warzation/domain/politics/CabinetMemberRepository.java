package com.warzation.domain.politics;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CabinetMemberRepository extends JpaRepository<CabinetMember, CabinetMember.Key> {

    List<CabinetMember> findByWorldIdAndCountryId(String worldId, String countryId);

    Optional<CabinetMember> findByWorldIdAndAccountId(String worldId, String accountId);
}
