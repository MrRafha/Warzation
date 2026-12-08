package com.warzation.domain.press;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NewspaperInviteRepository extends JpaRepository<NewspaperInvite, NewspaperInvite.Key> {

    List<NewspaperInvite> findByWorldIdAndAccountIdOrderByInvitedAt(String worldId, String accountId);

    List<NewspaperInvite> findByNewspaperIdOrderByInvitedAt(String newspaperId);

    void deleteByNewspaperId(String newspaperId);

    void deleteByWorldIdAndAccountId(String worldId, String accountId);
}
