package com.warzation.domain.market;

import com.warzation.domain.economy.Resource;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MarketOfferRepository extends JpaRepository<MarketOffer, String> {

    /** O livro: anúncios abertos do mais barato ao mais caro; no mesmo preço, o mais antigo primeiro. */
    @Query("select o from MarketOffer o where o.worldId = :worldId and o.resource = :resource"
            + " and o.status = com.warzation.domain.market.MarketOffer.Status.ABERTA"
            + " order by o.price asc, o.createdAt asc, o.id asc")
    List<MarketOffer> book(@Param("worldId") String worldId, @Param("resource") Resource resource,
            Pageable page);

    /**
     * O livro como um comprador do país {@code buyerCountry} o vê: sem os
     * anúncios de cidadãos de países que embargam o dele.
     */
    @Query("select o from MarketOffer o where o.worldId = :worldId and o.resource = :resource"
            + " and o.status = com.warzation.domain.market.MarketOffer.Status.ABERTA"
            + " and not exists (select 1 from WorldPlayer p, Embargo e where p.worldId = o.worldId"
            + " and p.accountId = o.sellerAccountId and e.worldId = o.worldId"
            + " and e.countryId = p.citizenshipCountryId and e.targetCountryId = :buyerCountry)"
            + " order by o.price asc, o.createdAt asc, o.id asc")
    List<MarketOffer> bookFor(@Param("worldId") String worldId, @Param("resource") Resource resource,
            @Param("buyerCountry") String buyerCountry, Pageable page);

    List<MarketOffer> findByWorldIdAndSellerAccountIdAndStatusOrderByCreatedAt(String worldId,
            String sellerAccountId, MarketOffer.Status status);

    Optional<MarketOffer> findFirstByWorldIdAndSellerAccountIdAndResourceOrderByCreatedAtDesc(String worldId,
            String sellerAccountId, Resource resource);

    List<MarketOffer> findTop20ByWorldIdAndSellerAccountIdAndStatusNotOrderByCreatedAtDesc(String worldId,
            String sellerAccountId, MarketOffer.Status status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from MarketOffer o where o.id = :id")
    Optional<MarketOffer> findByIdForUpdate(@Param("id") String id);
}
