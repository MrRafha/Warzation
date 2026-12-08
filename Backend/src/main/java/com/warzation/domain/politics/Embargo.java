package com.warzation.domain.politics;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.OffsetDateTime;

/**
 * Embargo de um país a outro (Docs/01, seção 5.4): os cidadãos do alvo não
 * compram os anúncios do mercado feitos por cidadãos de quem impôs.
 */
@Entity
@Table(name = "embargoes")
@IdClass(Embargo.Key.class)
public class Embargo {

    public record Key(String worldId, String countryId, String targetCountryId) implements Serializable {
        public Key() {
            this(null, null, null);
        }
    }

    @Id
    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    /** Quem impôs. */
    @Id
    @Column(name = "country_id", nullable = false, length = 10)
    private String countryId;

    @Id
    @Column(name = "target_country_id", nullable = false, length = 10)
    private String targetCountryId;

    @Column(name = "imposed_by", nullable = false, length = 50)
    private String imposedBy;

    @Column(name = "imposed_at", nullable = false)
    private OffsetDateTime imposedAt;

    protected Embargo() {
    }

    public Embargo(String worldId, String countryId, String targetCountryId, String imposedBy, OffsetDateTime at) {
        this.worldId = worldId;
        this.countryId = countryId;
        this.targetCountryId = targetCountryId;
        this.imposedBy = imposedBy;
        this.imposedAt = at;
    }

    public String getCountryId() {
        return countryId;
    }

    public String getTargetCountryId() {
        return targetCountryId;
    }

    public String getImposedBy() {
        return imposedBy;
    }

    public OffsetDateTime getImposedAt() {
        return imposedAt;
    }
}
