package com.warzation.domain.politics;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/**
 * Eleição de fundação da província independente (Docs/01, seção 8.7): votam
 * os jogadores na província, os candidatos são os líderes dos partidos com
 * sede ali, e o vencedor funda o país.
 */
@Entity
@Table(name = "founding_elections")
public class FoundingElection {

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Column(name = "country_id", nullable = false, length = 10)
    private String countryId;

    @Column(name = "province_id", nullable = false, length = 50)
    private String provinceId;

    @Column(name = "voting_starts_at", nullable = false)
    private OffsetDateTime votingStartsAt;

    @Column(name = "voting_ends_at", nullable = false)
    private OffsetDateTime votingEndsAt;

    @Column(name = "closed_at")
    private OffsetDateTime closedAt;

    @Column(name = "winner_account_id", length = 50)
    private String winnerAccountId;

    protected FoundingElection() {
    }

    public FoundingElection(String id, String worldId, String countryId, String provinceId,
            OffsetDateTime votingStartsAt, OffsetDateTime votingEndsAt) {
        this.id = id;
        this.worldId = worldId;
        this.countryId = countryId;
        this.provinceId = provinceId;
        this.votingStartsAt = votingStartsAt;
        this.votingEndsAt = votingEndsAt;
    }

    public void postpone(OffsetDateTime startsAt, OffsetDateTime endsAt) {
        this.votingStartsAt = startsAt;
        this.votingEndsAt = endsAt;
    }

    public void close(String winner, OffsetDateTime at) {
        this.winnerAccountId = winner;
        this.closedAt = at;
    }

    public boolean isVotingAt(OffsetDateTime at) {
        return closedAt == null && !at.isBefore(votingStartsAt) && at.isBefore(votingEndsAt);
    }

    public String getId() {
        return id;
    }

    public String getCountryId() {
        return countryId;
    }

    public String getProvinceId() {
        return provinceId;
    }

    public OffsetDateTime getVotingStartsAt() {
        return votingStartsAt;
    }

    public OffsetDateTime getVotingEndsAt() {
        return votingEndsAt;
    }

    public OffsetDateTime getClosedAt() {
        return closedAt;
    }

    public String getWinnerAccountId() {
        return winnerAccountId;
    }
}
