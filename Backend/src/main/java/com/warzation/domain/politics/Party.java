package com.warzation.domain.politics;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.Locale;

/**
 * Partido político (Docs/01, seção 8.2). Pertence ao país dono da província
 * sede, calculado na leitura: se a sede trocar de dono, o partido vai junto.
 */
@Entity
@Table(name = "parties")
public class Party {

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Column(name = "name", nullable = false, length = 50)
    private String name;

    @Column(name = "name_key", length = 50)
    private String nameKey;

    @Column(name = "acronym", length = 5)
    private String acronym;

    @Column(name = "manifesto", length = 500)
    private String manifesto;

    @Column(name = "ideology", length = 20)
    private String ideology;

    @Column(name = "open_access", nullable = false)
    private boolean openAccess;

    @Column(name = "hq_province_id", nullable = false, length = 50)
    private String hqProvinceId;

    @Column(name = "treasury", nullable = false)
    private long treasury;

    @Column(name = "founded_at", nullable = false, updatable = false)
    private OffsetDateTime foundedAt;

    @Column(name = "dissolved_at")
    private OffsetDateTime dissolvedAt;

    // Salário diário por pessoa de cada cargo (o líder não recebe).
    @Column(name = "salary_vice", nullable = false)
    private long salaryVice;

    @Column(name = "salary_porta_voz", nullable = false)
    private long salaryPortaVoz;

    @Column(name = "salary_secretario", nullable = false)
    private long salarySecretario;

    @Column(name = "salary_membro", nullable = false)
    private long salaryMembro;

    protected Party() {
    }

    public Party(String id, String worldId, String name, String hqProvinceId, OffsetDateTime foundedAt) {
        this.id = id;
        this.worldId = worldId;
        this.name = name;
        this.nameKey = keyOf(name);
        this.hqProvinceId = hqProvinceId;
        this.openAccess = true;
        this.foundedAt = foundedAt;
    }

    /** Chave de unicidade do nome: sem espaços nas pontas e sem diferença de maiúsculas. */
    public static String keyOf(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }

    public boolean isDissolved() {
        return dissolvedAt != null;
    }

    public void dissolve(OffsetDateTime at) {
        this.dissolvedAt = at;
        this.nameKey = null;
        this.treasury = 0;
    }

    public void deposit(long amount) {
        this.treasury += amount;
    }

    public void withdraw(long amount) {
        if (amount > treasury) {
            throw new IllegalStateException("caixa insuficiente");
        }
        this.treasury -= amount;
    }

    public void configure(boolean openAccess, String acronym, String manifesto, String ideology) {
        this.openAccess = openAccess;
        this.acronym = acronym;
        this.manifesto = manifesto;
        this.ideology = ideology;
    }

    /** Salário diário por pessoa do cargo; o líder não tem salário. */
    public long salary(PartyRole role) {
        return switch (role) {
            case LIDER -> 0;
            case VICE -> salaryVice;
            case PORTA_VOZ -> salaryPortaVoz;
            case SECRETARIO -> salarySecretario;
            case MEMBRO -> salaryMembro;
        };
    }

    public void setSalaries(long vice, long portaVoz, long secretario, long membro) {
        this.salaryVice = vice;
        this.salaryPortaVoz = portaVoz;
        this.salarySecretario = secretario;
        this.salaryMembro = membro;
    }

    public void setManifesto(String manifesto) {
        this.manifesto = manifesto;
    }

    public String getId() {
        return id;
    }

    public String getWorldId() {
        return worldId;
    }

    public String getName() {
        return name;
    }

    public String getAcronym() {
        return acronym;
    }

    public String getManifesto() {
        return manifesto;
    }

    public String getIdeology() {
        return ideology;
    }

    public boolean isOpenAccess() {
        return openAccess;
    }

    public String getHqProvinceId() {
        return hqProvinceId;
    }

    public long getTreasury() {
        return treasury;
    }

    public OffsetDateTime getFoundedAt() {
        return foundedAt;
    }

    public OffsetDateTime getDissolvedAt() {
        return dissolvedAt;
    }
}
