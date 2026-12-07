package com.warzation.domain.military;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ArmyUnitRepository extends JpaRepository<ArmyUnit, ArmyUnit.Key> {

    List<ArmyUnit> findByWorldIdAndAccountId(String worldId, String accountId);
}
