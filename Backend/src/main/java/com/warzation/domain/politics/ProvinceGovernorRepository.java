package com.warzation.domain.politics;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProvinceGovernorRepository extends JpaRepository<ProvinceGovernor, ProvinceGovernor.Key> {

    List<ProvinceGovernor> findByWorldId(String worldId);
}
