package com.warzation.domain.world;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PlayerBlockRepository extends JpaRepository<PlayerBlock, PlayerBlock.Key> {
}
