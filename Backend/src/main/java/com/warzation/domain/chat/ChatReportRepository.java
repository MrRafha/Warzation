package com.warzation.domain.chat;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatReportRepository extends JpaRepository<ChatReport, ChatReport.Key> {

    List<ChatReport> findByMessageIdIn(Collection<String> messageIds);
}
