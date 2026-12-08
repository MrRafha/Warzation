package com.warzation.domain.military;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/** Declaração de independência de uma província: junta assinaturas por 48 horas (Docs/01, seção 9.6). */
@Entity
@Table(name = "independence_declarations")
public class IndependenceDeclaration {

    /** ABERTA: junta assinaturas; GUERRA: virou guerra; VENCIDA: a guerra deu a independência. */
    public enum Status { ABERTA, GUERRA, VENCIDA, EXPIRADA, CANCELADA, PREMIADA }

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Column(name = "province_id", nullable = false, length = 50)
    private String provinceId;

    @Column(name = "country_id", nullable = false, length = 10)
    private String countryId;

    @Column(name = "opened_at", nullable = false)
    private OffsetDateTime openedAt;

    @Column(name = "expires_at", nullable = false)
    private OffsetDateTime expiresAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private Status status;

    @Column(name = "closed_at")
    private OffsetDateTime closedAt;

    @Column(name = "war_id", length = 36)
    private String warId;

    /** País criado pela vitória; o prêmio sai quando ele é fundado. */
    @Column(name = "new_country_id", length = 10)
    private String newCountryId;

    protected IndependenceDeclaration() {
    }

    public IndependenceDeclaration(String id, String worldId, String provinceId, String countryId,
            OffsetDateTime openedAt, OffsetDateTime expiresAt) {
        this.id = id;
        this.worldId = worldId;
        this.provinceId = provinceId;
        this.countryId = countryId;
        this.openedAt = openedAt;
        this.expiresAt = expiresAt;
        this.status = Status.ABERTA;
    }

    public void close(Status status, OffsetDateTime at) {
        this.status = status;
        this.closedAt = at;
    }

    public void startWar(String warId) {
        this.status = Status.GUERRA;
        this.warId = warId;
    }

    public void won(String newCountryId, OffsetDateTime at) {
        this.status = Status.VENCIDA;
        this.newCountryId = newCountryId;
        this.closedAt = at;
    }

    public void awarded() {
        this.status = Status.PREMIADA;
    }

    public String getId() {
        return id;
    }

    public String getWorldId() {
        return worldId;
    }

    public String getProvinceId() {
        return provinceId;
    }

    public String getCountryId() {
        return countryId;
    }

    public OffsetDateTime getOpenedAt() {
        return openedAt;
    }

    public OffsetDateTime getExpiresAt() {
        return expiresAt;
    }

    public Status getStatus() {
        return status;
    }

    public OffsetDateTime getClosedAt() {
        return closedAt;
    }

    public String getWarId() {
        return warId;
    }

    public String getNewCountryId() {
        return newCountryId;
    }
}
