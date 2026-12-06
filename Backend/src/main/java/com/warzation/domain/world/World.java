package com.warzation.domain.world;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Mundo: uma temporada com mapa, países e jogadores próprios. */
@Entity
@Table(name = "worlds")
public class World {

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "scenario_id", nullable = false, length = 50)
    private String scenarioId;

    @Column(name = "name", nullable = false, length = 60)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private WorldStatus status;

    @Column(name = "max_players", nullable = false)
    private int maxPlayers;

    @Column(name = "season_days", nullable = false)
    private int seasonDays;

    @Column(name = "opens_at", nullable = false)
    private OffsetDateTime opensAt;

    @Column(name = "registration_ends_at", nullable = false)
    private OffsetDateTime registrationEndsAt;

    @Column(name = "ends_at", nullable = false)
    private OffsetDateTime endsAt;

    @Column(name = "created_by", nullable = false, length = 50)
    private String createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected World() {
    }

    public World(String scenarioId, String name, int maxPlayers, int seasonDays, OffsetDateTime opensAt,
            OffsetDateTime registrationEndsAt, OffsetDateTime endsAt, String createdBy) {
        this.id = UUID.randomUUID().toString();
        this.scenarioId = scenarioId;
        this.name = name;
        this.status = WorldStatus.OPEN;
        this.maxPlayers = maxPlayers;
        this.seasonDays = seasonDays;
        this.opensAt = opensAt;
        this.registrationEndsAt = registrationEndsAt;
        this.endsAt = endsAt;
        this.createdBy = createdBy;
        this.createdAt = opensAt;
        this.updatedAt = opensAt;
    }

    public boolean acceptsPlayersAt(OffsetDateTime now) {
        return status == WorldStatus.OPEN && now.isBefore(registrationEndsAt);
    }

    public void touch(OffsetDateTime at) {
        this.updatedAt = at;
    }

    /** Para testes e para o calendário futuro da temporada. */
    public void changeStatus(WorldStatus status) {
        this.status = status;
    }

    /** Para testes: limita as vagas. */
    public void changeMaxPlayers(int maxPlayers) {
        this.maxPlayers = maxPlayers;
    }

    public String getId() {
        return id;
    }

    public String getScenarioId() {
        return scenarioId;
    }

    public String getName() {
        return name;
    }

    public WorldStatus getStatus() {
        return status;
    }

    public int getMaxPlayers() {
        return maxPlayers;
    }

    public int getSeasonDays() {
        return seasonDays;
    }

    /**
     * Dia da temporada em {@code now}, de 0 a {@code seasonDays}. A duração de
     * um dia vem das datas gravadas, então não depende da velocidade atual.
     */
    public int dayAt(OffsetDateTime now) {
        long total = java.time.Duration.between(opensAt, endsAt).toMillis();
        long elapsed = java.time.Duration.between(opensAt, now).toMillis();
        if (elapsed <= 0 || total <= 0) {
            return 0;
        }
        return (int) Math.min(seasonDays, elapsed * seasonDays / total);
    }

    public OffsetDateTime getOpensAt() {
        return opensAt;
    }

    public OffsetDateTime getRegistrationEndsAt() {
        return registrationEndsAt;
    }

    public OffsetDateTime getEndsAt() {
        return endsAt;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
