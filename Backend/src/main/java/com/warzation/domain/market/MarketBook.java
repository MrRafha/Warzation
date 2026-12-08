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
 * O livro de um recurso num mundo. Toda mudança no livro trava esta linha,
 * e ela guarda o último ponto do gráfico: como o livro só muda por comando,
 * os pontos vencidos desde a última mudança são gravados com o livro como
 * está, antes de aplicar a próxima.
 */
@Entity
@Table(name = "market_books")
@IdClass(MarketBook.Key.class)
public class MarketBook {

    public record Key(String worldId, Resource resource) implements Serializable {
        public Key() {
            this(null, null);
        }
    }

    @Id
    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "resource", nullable = false, length = 20)
    private Resource resource;

    @Column(name = "charted_at")
    private OffsetDateTime chartedAt;

    protected MarketBook() {
    }

    public MarketBook(String worldId, Resource resource) {
        this.worldId = worldId;
        this.resource = resource;
    }

    public OffsetDateTime getChartedAt() {
        return chartedAt;
    }

    public void charted(OffsetDateTime at) {
        this.chartedAt = at;
    }

    public String getWorldId() {
        return worldId;
    }

    public Resource getResource() {
        return resource;
    }
}
