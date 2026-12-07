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

    // Prédios de partido (nível gravado, sem a obra em curso).
    @Column(name = "building_sede_formacao", nullable = false)
    private int buildingSedeFormacao;

    @Column(name = "building_quartel_general", nullable = false)
    private int buildingQuartelGeneral;

    @Column(name = "building_agencia_viagens", nullable = false)
    private int buildingAgenciaViagens;

    @Column(name = "building_assessoria_imprensa", nullable = false)
    private int buildingAssessoriaImprensa;

    /** Obra em curso (uma por vez); o prédio sobe um nível em {@code buildEndsAt}. */
    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    @Column(name = "build_type", length = 30)
    private PartyBuilding buildType;

    @Column(name = "build_ends_at")
    private OffsetDateTime buildEndsAt;

    /** Início da obra em curso; nulo nas obras de antes da V24. */
    @Column(name = "build_started_at")
    private OffsetDateTime buildStartedAt;

    /** Total investido em prédios: a manutenção é uma fração dele. */
    @Column(name = "invested", nullable = false)
    private long invested;

    @Column(name = "maintenance_debt", nullable = false)
    private long maintenanceDebt;

    @Column(name = "hq_moved_at")
    private OffsetDateTime hqMovedAt;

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
        this.maintenanceDebt = 0;
        this.buildType = null;
        this.buildEndsAt = null;
        this.buildStartedAt = null;
    }

    /** Entra no caixa; uma dívida de manutenção é paga primeiro. */
    public void deposit(long amount) {
        this.treasury += amount;
        long paid = Math.min(maintenanceDebt, treasury);
        this.maintenanceDebt -= paid;
        this.treasury -= paid;
    }

    /**
     * Cobra a manutenção do caixa; o que faltar vira dívida (bônus param,
     * salários não saem e não se constrói até uma doação cobrir).
     */
    public void chargeMaintenance(long amount) {
        long paid = Math.min(amount, treasury);
        this.treasury -= paid;
        this.maintenanceDebt += amount - paid;
    }

    public boolean inDebt() {
        return maintenanceDebt > 0;
    }

    /** Aplica a obra que já terminou. Chamado com o partido bloqueado. */
    public void settle(OffsetDateTime now) {
        if (buildEndsAt != null && !now.isBefore(buildEndsAt)) {
            setLevel(buildType, level(buildType) + 1);
            this.buildType = null;
            this.buildEndsAt = null;
            this.buildStartedAt = null;
        }
    }

    /** Nível gravado do prédio, sem a obra em curso. */
    public int level(PartyBuilding building) {
        return switch (building) {
            case SEDE_FORMACAO -> buildingSedeFormacao;
            case QUARTEL_GENERAL -> buildingQuartelGeneral;
            case AGENCIA_VIAGENS -> buildingAgenciaViagens;
            case ASSESSORIA_IMPRENSA -> buildingAssessoriaImprensa;
        };
    }

    /** Nível do prédio no instante pedido: conta a obra que já terminou. */
    public int levelAt(PartyBuilding building, OffsetDateTime now) {
        boolean finished = buildType == building && buildEndsAt != null && !now.isBefore(buildEndsAt);
        return level(building) + (finished ? 1 : 0);
    }

    public boolean isBuildingAt(OffsetDateTime now) {
        return buildEndsAt != null && now.isBefore(buildEndsAt);
    }

    /** Começa a obra depois de {@link #settle}, já pagando do caixa. */
    public void startBuild(PartyBuilding building, OffsetDateTime startedAt, OffsetDateTime endsAt, long cost) {
        withdraw(cost);
        this.invested += cost;
        this.buildType = building;
        this.buildStartedAt = startedAt;
        this.buildEndsAt = endsAt;
    }

    public OffsetDateTime getBuildStartedAt() {
        return buildStartedAt;
    }

    /** Muda a sede, já pagando do caixa. */
    public void moveHq(String provinceId, OffsetDateTime at, long cost) {
        withdraw(cost);
        this.hqProvinceId = provinceId;
        this.hqMovedAt = at;
    }

    private void setLevel(PartyBuilding building, int level) {
        switch (building) {
            case SEDE_FORMACAO -> buildingSedeFormacao = level;
            case QUARTEL_GENERAL -> buildingQuartelGeneral = level;
            case AGENCIA_VIAGENS -> buildingAgenciaViagens = level;
            case ASSESSORIA_IMPRENSA -> buildingAssessoriaImprensa = level;
        }
    }

    public PartyBuilding getBuildType() {
        return buildType;
    }

    public OffsetDateTime getBuildEndsAt() {
        return buildEndsAt;
    }

    public long getInvested() {
        return invested;
    }

    public long getMaintenanceDebt() {
        return maintenanceDebt;
    }

    public OffsetDateTime getHqMovedAt() {
        return hqMovedAt;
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
