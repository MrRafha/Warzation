package com.warzation.domain.politics;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.OffsetDateTime;
import java.util.Objects;

/** Voto num partido (Docs/01, seção 8.4): um por eleitor e tipo, imutável e público. */
@Entity
@Table(name = "election_votes")
@IdClass(ElectionVote.Key.class)
public class ElectionVote {

    @Id
    @Column(name = "election_id", nullable = false, length = 36)
    private String electionId;

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, length = 12)
    private ElectionKind kind;

    @Id
    @Column(name = "voter_account_id", nullable = false, length = 50)
    private String voterAccountId;

    @Column(name = "party_id", nullable = false, length = 36)
    private String partyId;

    @Column(name = "voted_at", nullable = false, updatable = false)
    private OffsetDateTime votedAt;

    protected ElectionVote() {
    }

    public ElectionVote(String electionId, ElectionKind kind, String voterAccountId, String partyId,
            OffsetDateTime votedAt) {
        this.electionId = electionId;
        this.kind = kind;
        this.voterAccountId = voterAccountId;
        this.partyId = partyId;
        this.votedAt = votedAt;
    }

    public ElectionKind getKind() {
        return kind;
    }

    public String getVoterAccountId() {
        return voterAccountId;
    }

    public String getPartyId() {
        return partyId;
    }

    public OffsetDateTime getVotedAt() {
        return votedAt;
    }

    public static class Key implements Serializable {
        private String electionId;
        private ElectionKind kind;
        private String voterAccountId;

        protected Key() {
        }

        public Key(String electionId, ElectionKind kind, String voterAccountId) {
            this.electionId = electionId;
            this.kind = kind;
            this.voterAccountId = voterAccountId;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && Objects.equals(electionId, key.electionId) && kind == key.kind
                    && Objects.equals(voterAccountId, key.voterAccountId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(electionId, kind, voterAccountId);
        }
    }
}
