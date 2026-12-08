package com.warzation.domain.market;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/** Última abertura diária do leilão de fábricas de um mundo; a linha também serializa a abertura. */
@Entity
@Table(name = "auction_clocks")
public class AuctionClock {

    @Id
    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Column(name = "factories_opened_at")
    private OffsetDateTime factoriesOpenedAt;

    protected AuctionClock() {
    }

    public AuctionClock(String worldId) {
        this.worldId = worldId;
    }

    public void opened(OffsetDateTime at) {
        this.factoriesOpenedAt = at;
    }

    public OffsetDateTime getFactoriesOpenedAt() {
        return factoriesOpenedAt;
    }
}
