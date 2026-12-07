package com.warzation.domain.politics;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;

/**
 * Candidatura congelada no início da votação: na presidencial, o candidato
 * do partido; na parlamentar, a lista do partido.
 */
@Entity
@Table(name = "election_candidates")
@IdClass(ElectionCandidate.Key.class)
public class ElectionCandidate {

    @Id
    @Column(name = "election_id", nullable = false, length = 36)
    private String electionId;

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, length = 12)
    private ElectionKind kind;

    @Id
    @Column(name = "party_id", nullable = false, length = 36)
    private String partyId;

    @Column(name = "account_id", length = 50)
    private String accountId;

    @Column(name = "votes")
    private Long votes;

    @Column(name = "seats")
    private Integer seats;

    protected ElectionCandidate() {
    }

    public ElectionCandidate(String electionId, ElectionKind kind, String partyId, String accountId) {
        this.electionId = electionId;
        this.kind = kind;
        this.partyId = partyId;
        this.accountId = accountId;
    }

    /** Resultado: votos válidos (nulo se a candidatura caiu) e cadeiras ganhas. */
    public void result(Long votes, Integer seats) {
        this.votes = votes;
        this.seats = seats;
    }

    public String getElectionId() {
        return electionId;
    }

    public ElectionKind getKind() {
        return kind;
    }

    public String getPartyId() {
        return partyId;
    }

    public String getAccountId() {
        return accountId;
    }

    public Long getVotes() {
        return votes;
    }

    public Integer getSeats() {
        return seats;
    }

    public static class Key implements Serializable {
        private String electionId;
        private ElectionKind kind;
        private String partyId;

        protected Key() {
        }

        public Key(String electionId, ElectionKind kind, String partyId) {
            this.electionId = electionId;
            this.kind = kind;
            this.partyId = partyId;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && Objects.equals(electionId, key.electionId) && kind == key.kind
                    && Objects.equals(partyId, key.partyId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(electionId, kind, partyId);
        }
    }
}
