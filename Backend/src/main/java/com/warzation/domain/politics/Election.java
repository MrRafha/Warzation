package com.warzation.domain.politics;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/**
 * Eleição de um país num ciclo (Docs/01, seção 8.4): candidaturas, 24 horas
 * de votação e o resultado. Presidencial e parlamentar no mesmo dia.
 */
@Entity
@Table(name = "elections")
public class Election {

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Column(name = "country_id", nullable = false, length = 10)
    private String countryId;

    @Column(name = "candidacy_at", nullable = false)
    private OffsetDateTime candidacyAt;

    @Column(name = "voting_starts_at", nullable = false)
    private OffsetDateTime votingStartsAt;

    @Column(name = "voting_ends_at", nullable = false)
    private OffsetDateTime votingEndsAt;

    @Column(name = "frozen", nullable = false)
    private boolean frozen;

    /** Tamanho do parlamento nesta eleição. */
    @Column(name = "seats", nullable = false)
    private int seats;

    @Column(name = "closed_at")
    private OffsetDateTime closedAt;

    @Column(name = "president_account_id", length = 50)
    private String presidentAccountId;

    protected Election() {
    }

    public Election(String id, String worldId, String countryId, OffsetDateTime candidacyAt,
            OffsetDateTime votingStartsAt, OffsetDateTime votingEndsAt, int seats) {
        this.id = id;
        this.worldId = worldId;
        this.countryId = countryId;
        this.candidacyAt = candidacyAt;
        this.votingStartsAt = votingStartsAt;
        this.votingEndsAt = votingEndsAt;
        this.seats = seats;
    }

    public boolean isVotingAt(OffsetDateTime now) {
        return !now.isBefore(votingStartsAt) && now.isBefore(votingEndsAt);
    }

    public void freeze() {
        this.frozen = true;
    }

    public void close(OffsetDateTime at, String presidentAccountId) {
        this.closedAt = at;
        this.presidentAccountId = presidentAccountId;
    }

    public String getId() {
        return id;
    }

    public String getWorldId() {
        return worldId;
    }

    public String getCountryId() {
        return countryId;
    }

    public OffsetDateTime getCandidacyAt() {
        return candidacyAt;
    }

    public OffsetDateTime getVotingStartsAt() {
        return votingStartsAt;
    }

    public OffsetDateTime getVotingEndsAt() {
        return votingEndsAt;
    }

    public boolean isFrozen() {
        return frozen;
    }

    public int getSeats() {
        return seats;
    }

    public OffsetDateTime getClosedAt() {
        return closedAt;
    }

    public String getPresidentAccountId() {
        return presidentAccountId;
    }
}
