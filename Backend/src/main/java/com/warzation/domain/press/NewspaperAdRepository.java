package com.warzation.domain.press;

import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NewspaperAdRepository extends JpaRepository<NewspaperAd, String> {

    List<NewspaperAd> findByNewspaperIdAndEndsAtAfterOrderByCreatedAt(String newspaperId, OffsetDateTime now);

    long countByNewspaperIdAndEndsAtAfter(String newspaperId, OffsetDateTime now);
}
