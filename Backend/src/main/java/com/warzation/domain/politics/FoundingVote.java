package com.warzation.domain.politics;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.OffsetDateTime;
import java.util.Objects;

/** Voto na eleição de fundação: um por jogador. */
@Entity
@Table(name = "founding_votes")
@IdClass(FoundingVote.Key.class)
public class FoundingVote {

    @Id
    @Column(name = "election_id", nullable = false, length = 36)
    private String electionId;

    @Id
    @Column(name = "voter_account_id", nullable = false, length = 50)
    private String voterAccountId;

    @Column(name = "candidate_account_id", nullable = false, length = 50)
    private String candidateAccountId;

    @Column(name = "voted_at", nullable = false)
    private OffsetDateTime votedAt;

    protected FoundingVote() {
    }

    public FoundingVote(String electionId, String voterAccountId, String candidateAccountId, OffsetDateTime votedAt) {
        this.electionId = electionId;
        this.voterAccountId = voterAccountId;
        this.candidateAccountId = candidateAccountId;
        this.votedAt = votedAt;
    }

    public String getVoterAccountId() {
        return voterAccountId;
    }

    public String getCandidateAccountId() {
        return candidateAccountId;
    }

    public OffsetDateTime getVotedAt() {
        return votedAt;
    }

    public static class Key implements Serializable {
        private String electionId;
        private String voterAccountId;

        protected Key() {
        }

        public Key(String electionId, String voterAccountId) {
            this.electionId = electionId;
            this.voterAccountId = voterAccountId;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && Objects.equals(electionId, key.electionId)
                    && Objects.equals(voterAccountId, key.voterAccountId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(electionId, voterAccountId);
        }
    }
}
