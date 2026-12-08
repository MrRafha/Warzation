package com.warzation.domain.world;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlayerBadgeRepository extends JpaRepository<PlayerBadge, PlayerBadge.Key> {

    List<PlayerBadge> findByWorldIdAndAccountIdOrderByEarnedAt(String worldId, String accountId);
}
