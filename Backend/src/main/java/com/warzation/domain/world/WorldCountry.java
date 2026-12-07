package com.warzation.domain.world;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

/** País de um mundo; no começo, um por estado do cenário. */
@Entity
@Table(name = "world_countries")
@IdClass(WorldKey.class)
public class WorldCountry {

    @Id
    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Id
    @Column(name = "id", nullable = false, length = 10)
    private String id;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "treasury", nullable = false)
    private long treasury;

    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    @Column(name = "government_form", nullable = false, length = 30)
    private com.warzation.domain.politics.GovernmentForm governmentForm =
            com.warzation.domain.politics.GovernmentForm.REPUBLICA;

    /** Chefe de Estado; nulo até a primeira eleição. */
    @Column(name = "head_account_id", length = 50)
    private String headAccountId;

    /** Primeiro-ministro no parlamentarismo e na monarquia (Docs/01, seção 8.1). */
    @Column(name = "prime_minister_account_id", length = 50)
    private String primeMinisterAccountId;

    /** Última troca de forma de governo: trava a próxima por 7 dias. */
    @Column(name = "form_changed_at")
    private java.time.OffsetDateTime formChangedAt;

    /** Cadeiras do parlamento a partir da próxima eleição (lei Tamanho do parlamento). */
    @Column(name = "parliament_size", nullable = false)
    private int parliamentSize = 50;

    /** Imposto por tipo de fábrica, em % (lei de Imposto, Docs/01, seção 8.5). */
    @Column(name = "tax_diamante", nullable = false)
    private int taxDiamante;

    @Column(name = "tax_couro", nullable = false)
    private int taxCouro;

    @Column(name = "tax_trm", nullable = false)
    private int taxTrm;

    @Column(name = "tax_petroleo", nullable = false)
    private int taxPetroleo;

    @Column(name = "tax_ouro", nullable = false)
    private int taxOuro;

    protected WorldCountry() {
    }

    public WorldCountry(String worldId, String id, String name) {
        this.worldId = worldId;
        this.id = id;
        this.name = name;
    }

    public String getWorldId() {
        return worldId;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public int tax(com.warzation.domain.economy.FactoryType type) {
        return switch (type) {
            case DIAMANTE -> taxDiamante;
            case COURO -> taxCouro;
            case TRM -> taxTrm;
            case PETROLEO -> taxPetroleo;
            case OURO -> taxOuro;
        };
    }

    public void setTax(com.warzation.domain.economy.FactoryType type, int percent) {
        switch (type) {
            case DIAMANTE -> taxDiamante = percent;
            case COURO -> taxCouro = percent;
            case TRM -> taxTrm = percent;
            case PETROLEO -> taxPetroleo = percent;
            case OURO -> taxOuro = percent;
        }
    }

    public void rename(String name) {
        this.name = name;
    }

    public void setParliamentSize(int seats) {
        this.parliamentSize = seats;
    }

    public void setHead(String accountId) {
        this.headAccountId = accountId;
    }

    public void setPrimeMinister(String accountId) {
        this.primeMinisterAccountId = accountId;
    }

    /** Troca a forma de governo; fora do parlamentarismo e da monarquia não há primeiro-ministro. */
    public void changeForm(com.warzation.domain.politics.GovernmentForm form, java.time.OffsetDateTime at) {
        this.governmentForm = form;
        this.formChangedAt = at;
        if (!form.parliamentary()) {
            this.primeMinisterAccountId = null;
        }
    }

    public String getPrimeMinisterAccountId() {
        return primeMinisterAccountId;
    }

    public java.time.OffsetDateTime getFormChangedAt() {
        return formChangedAt;
    }

    /**
     * Quem exerce os poderes do chefe de Estado da república: o primeiro-ministro
     * no parlamentarismo e na monarquia; o chefe de Estado nas demais.
     */
    public String getRulerAccountId() {
        return governmentForm.parliamentary() ? primeMinisterAccountId : headAccountId;
    }

    public com.warzation.domain.politics.GovernmentForm getGovernmentForm() {
        return governmentForm;
    }

    public String getHeadAccountId() {
        return headAccountId;
    }

    public int getParliamentSize() {
        return parliamentSize;
    }

    public long getTreasury() {
        return treasury;
    }
}
