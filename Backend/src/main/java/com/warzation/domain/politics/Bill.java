package com.warzation.domain.politics;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/** Projeto de lei em votação ou já decidido (Docs/01, seção 8.5). */
@Entity
@Table(name = "bills")
public class Bill {

    public enum Status {
        ABERTO,
        APROVADO,
        /** Aprovado, mas impossível de aplicar (ex.: nome já usado). */
        NAO_APLICADO,
        REJEITADO,
        VETADO,
        RETIRADO
    }

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Column(name = "country_id", nullable = false, length = 10)
    private String countryId;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, length = 30)
    private BillKind kind;

    @Column(name = "title", nullable = false, length = 100)
    private String title;

    @Column(name = "description", nullable = false, length = 1000)
    private String description;

    @Column(name = "params", length = 100)
    private String params;

    @Column(name = "proposer_account_id", nullable = false, length = 50)
    private String proposerAccountId;

    @Column(name = "proposed_at", nullable = false, updatable = false)
    private OffsetDateTime proposedAt;

    @Column(name = "ends_at", nullable = false)
    private OffsetDateTime endsAt;

    /** Quando o chefe de Estado devolveu o projeto ao parlamento (uma vez só). */
    @Column(name = "returned_at")
    private OffsetDateTime returnedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private Status status;

    @Column(name = "closed_at")
    private OffsetDateTime closedAt;

    @Column(name = "yes_votes")
    private Integer yesVotes;

    @Column(name = "no_votes")
    private Integer noVotes;

    @Column(name = "eligible_voters")
    private Integer eligibleVoters;

    protected Bill() {
    }

    public Bill(String id, String worldId, String countryId, BillKind kind, String title, String description,
            String params, String proposerAccountId, OffsetDateTime proposedAt, OffsetDateTime endsAt) {
        this.id = id;
        this.worldId = worldId;
        this.countryId = countryId;
        this.kind = kind;
        this.title = title;
        this.description = description;
        this.params = params;
        this.proposerAccountId = proposerAccountId;
        this.proposedAt = proposedAt;
        this.endsAt = endsAt;
        this.status = Status.ABERTO;
    }

    public boolean isOpen() {
        return status == Status.ABERTO;
    }

    /** Fecha a votação com a contagem final. */
    public void decide(Status status, OffsetDateTime at, int yes, int no, int eligible) {
        this.status = status;
        this.closedAt = at;
        this.yesVotes = yes;
        this.noVotes = no;
        this.eligibleVoters = eligible;
    }

    /** Devolução ao parlamento: a votação recomeça com novo prazo (os votos são apagados à parte). */
    public void returnToParliament(OffsetDateTime at, OffsetDateTime endsAt) {
        this.returnedAt = at;
        this.endsAt = endsAt;
    }

    public OffsetDateTime getReturnedAt() {
        return returnedAt;
    }

    /** Encerra sem contagem (veto ou retirada). */
    public void stop(Status status, OffsetDateTime at) {
        this.status = status;
        this.closedAt = at;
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

    public BillKind getKind() {
        return kind;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getParams() {
        return params;
    }

    public String getProposerAccountId() {
        return proposerAccountId;
    }

    public OffsetDateTime getProposedAt() {
        return proposedAt;
    }

    public OffsetDateTime getEndsAt() {
        return endsAt;
    }

    public Status getStatus() {
        return status;
    }

    public OffsetDateTime getClosedAt() {
        return closedAt;
    }

    public Integer getYesVotes() {
        return yesVotes;
    }

    public Integer getNoVotes() {
        return noVotes;
    }

    public Integer getEligibleVoters() {
        return eligibleVoters;
    }
}
