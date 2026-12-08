package com.warzation.domain.press;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NewspaperSubscriptionRepository
        extends JpaRepository<NewspaperSubscription, NewspaperSubscription.Key> {

    long countByNewspaperId(String newspaperId);

    void deleteByNewspaperId(String newspaperId);

    /** Assinantes por jornal: pares [id do jornal, quantidade]. */
    @Query("select s.newspaperId, count(s) from NewspaperSubscription s where s.newspaperId in :ids"
            + " group by s.newspaperId")
    List<Object[]> countAll(@Param("ids") List<String> ids);
}
