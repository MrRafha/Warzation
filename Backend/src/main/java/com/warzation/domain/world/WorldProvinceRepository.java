package com.warzation.domain.world;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorldProvinceRepository extends JpaRepository<WorldProvince, WorldKey> {

    List<WorldProvince> findByWorldId(String worldId);
}
