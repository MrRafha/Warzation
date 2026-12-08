package com.warzation.domain.world;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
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

    /** Nulo em mundo sem temporada (Fase A). */
    @Column(name = "season_days")
    private Integer seasonDays;

    @Column(name = "opens_at", nullable = false)
    private OffsetDateTime opensAt;

    @Column(name = "registration_ends_at")
    private OffsetDateTime registrationEndsAt;

    @Column(name = "ends_at")
    private OffsetDateTime endsAt;

    @Column(name = "created_by", nullable = false, length = 50)
    private String createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    /** Quando vence a próxima virada do dia; nulo em mundos anteriores ao relógio. */
    @Column(name = "next_day_at")
    private OffsetDateTime nextDayAt;

    /** Viradas do dia já aplicadas. */
    @Column(name = "days_processed", nullable = false)
    private long daysProcessed;

    /** Viradas descartadas por excederem a recuperação máxima após o servidor ficar desligado. */
    @Column(name = "days_skipped", nullable = false)
    private long daysSkipped;

    protected World() {
    }

    public World(String scenarioId, String name, int maxPlayers, Integer seasonDays, OffsetDateTime opensAt,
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
        return status == WorldStatus.OPEN && (registrationEndsAt == null || now.isBefore(registrationEndsAt));
    }

    /** Agenda a próxima virada do dia. */
    public void scheduleNextDay(OffsetDateTime at) {
        this.nextDayAt = at;
    }

    /** Descarta {@code count} viradas vencidas, avançando a agenda sem aplicá-las. */
    public void skipDays(long count, Duration day) {
        this.nextDayAt = nextDayAt.plus(day.multipliedBy(count));
        this.daysProcessed += count;
        this.daysSkipped += count;
    }

    /** Registra a virada aplicada e agenda a seguinte. */
    public void dayApplied(Duration day) {
        this.nextDayAt = nextDayAt.plus(day);
        this.daysProcessed++;
    }

    public OffsetDateTime getNextDayAt() {
        return nextDayAt;
    }

    public long getDaysProcessed() {
        return daysProcessed;
    }

    public long getDaysSkipped() {
        return daysSkipped;
    }

    public void touch(OffsetDateTime at) {
        this.updatedAt = at;
    }

    /** Para testes e para o calendário futuro da temporada. */
    /** Aviso do admin para todos os jogadores do mundo; nulo = sem aviso. */
    @Column(name = "admin_notice", length = 500)
    private String adminNotice;

    @Column(name = "admin_notice_at")
    private OffsetDateTime adminNoticeAt;

    public void notice(String text, OffsetDateTime at) {
        this.adminNotice = text;
        this.adminNoticeAt = text == null ? null : at;
    }

    public String getAdminNotice() {
        return adminNotice;
    }

    public OffsetDateTime getAdminNoticeAt() {
        return adminNoticeAt;
    }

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

    public Integer getSeasonDays() {
        return seasonDays;
    }

    public boolean hasSeason() {
        return endsAt != null;
    }

    /**
     * Dia do mundo em {@code now}. Com temporada, vai de 0 a {@code seasonDays}
     * e a duração de um dia vem das datas gravadas, então não depende da
     * velocidade atual. Sem temporada, é o número de viradas do dia aplicadas.
     */
    public int dayAt(OffsetDateTime now) {
        if (!hasSeason()) {
            return (int) daysProcessed;
        }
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
