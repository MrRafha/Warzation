package com.warzation.domain.market;

import com.warzation.domain.economy.Resource;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.OffsetDateTime;

/**
 * Ponto do gráfico do mercado: o preço (média ponderada pela quantidade dos
 * anúncios mais baratos naquele instante) e as vendas do intervalo que
 * termina nele.
 */
@Entity
@Table(name = "market_points")
@IdClass(MarketPoint.Key.class)
public class MarketPoint {

    public record Key(String worldId, Resource resource, OffsetDateTime at) implements Serializable {
        public Key() {
            this(null, null, null);
        }
    }

    @Id
    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "resource", nullable = false, length = 20)
    private Resource resource;

    @Id
    @Column(name = "at", nullable = false)
    private OffsetDateTime at;

    /** Nulo quando não havia anúncio. */
    @Column(name = "price")
    private Long price;

    /** Média dos preços das vendas do intervalo; nula sem venda. */
    @Column(name = "sale_average")
    private Long saleAverage;

    @Column(name = "volume", nullable = false)
    private long volume;

    @Column(name = "trades", nullable = false)
    private int trades;

    protected MarketPoint() {
    }

    public MarketPoint(String worldId, Resource resource, OffsetDateTime at, Long price, Long saleAverage,
            long volume, int trades) {
        this.worldId = worldId;
        this.resource = resource;
        this.at = at;
        this.price = price;
        this.saleAverage = saleAverage;
        this.volume = volume;
        this.trades = trades;
    }

    public OffsetDateTime getAt() {
        return at;
    }

    public Long getPrice() {
        return price;
    }

    public Long getSaleAverage() {
        return saleAverage;
    }

    public long getVolume() {
        return volume;
    }

    public int getTrades() {
        return trades;
    }
}
