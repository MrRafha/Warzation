package com.warzation.domain.press;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NewspaperStaffRepository extends JpaRepository<NewspaperStaff, NewspaperStaff.Key> {

    List<NewspaperStaff> findByNewspaperIdOrderByJoinedAt(String newspaperId);

    Optional<NewspaperStaff> findFirstByWorldIdAndAccountId(String worldId, String accountId);

    long countByNewspaperIdAndRole(String newspaperId, NewspaperRole role);

    void deleteByNewspaperId(String newspaperId);
}
