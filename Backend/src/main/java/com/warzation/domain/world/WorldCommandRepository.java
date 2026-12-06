package com.warzation.domain.world;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorldCommandRepository extends JpaRepository<WorldCommand, UUID> {
}
