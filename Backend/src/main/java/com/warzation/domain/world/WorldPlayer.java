package com.warzation.domain.world;

import com.warzation.domain.economy.Resource;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.OffsetDateTime;

/** Jogador: o personagem de uma conta dentro de um mundo. */
@Entity
@Table(name = "world_players")
@IdClass(WorldPlayerKey.class)
public class WorldPlayer {

    @Id
    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Id
    @Column(name = "account_id", nullable = false, length = 50)
    private String accountId;

    @Column(name = "level", nullable = false)
    private int level;

    @Column(name = "xp", nullable = false)
    private long xp;

    @Column(name = "hp", nullable = false)
    private int hp;

    @Column(name = "hp_updated_at", nullable = false)
    private OffsetDateTime hpUpdatedAt;

    @Column(name = "money", nullable = false)
    private long money;

    @Column(name = "diamonds", nullable = false)
    private int diamonds;

    @Column(name = "pills", nullable = false)
    private int pills;

    @Column(name = "citizenship_country_id", nullable = false, length = 10)
    private String citizenshipCountryId;

    @Column(name = "location_province_id", nullable = false, length = 50)
    private String locationProvinceId;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private OffsetDateTime joinedAt;

    @Column(name = "left_at")
    private OffsetDateTime leftAt;

    /** Último uso de pílulas, para a espera entre usos. */
    @Column(name = "pill_used_at")
    private OffsetDateTime pillUsedAt;

    /** Destino da viagem em curso; a localização só muda na chegada. */
    @Column(name = "travel_to_province_id", length = 50)
    private String travelToProvinceId;

    @Column(name = "travel_arrives_at")
    private OffsetDateTime travelArrivesAt;

    /** Fábrica onde o jogador tem emprego (um por vez). */
    @Column(name = "job_factory_id", length = 36)
    private String jobFactoryId;

    // Armazém pessoal (Docs/01, seção 5.2).
    @Column(name = "stock_couro", nullable = false)
    private long stockCouro;

    @Column(name = "stock_trm", nullable = false)
    private long stockTrm;

    @Column(name = "stock_petroleo", nullable = false)
    private long stockPetroleo;

    @Column(name = "stock_ouro", nullable = false)
    private long stockOuro;

    protected WorldPlayer() {
    }

    public WorldPlayer(String worldId, String accountId, String citizenshipCountryId, String locationProvinceId,
            long startingMoney, int maxHp, OffsetDateTime joinedAt) {
        this.worldId = worldId;
        this.accountId = accountId;
        this.level = 1;
        this.xp = 0;
        this.hp = maxHp;
        this.hpUpdatedAt = joinedAt;
        this.money = startingMoney;
        this.citizenshipCountryId = citizenshipCountryId;
        this.locationProvinceId = locationProvinceId;
        this.joinedAt = joinedAt;
    }

    public boolean isActive() {
        return leftAt == null;
    }

    public void leave(OffsetDateTime at) {
        this.leftAt = at;
    }

    /** Volta ao mundo com o mesmo personagem. */
    public void rejoin() {
        this.leftAt = null;
    }

    /**
     * Aplica o que o tempo já resolveu: a regeneração do HP e a chegada da
     * viagem. Chamado com a linha bloqueada, antes de cada ação.
     */
    public void settle(OffsetDateTime now, int maxHp, int perTick, Duration tick) {
        Energy.State state = Energy.regenerate(hp, hpUpdatedAt, now, maxHp, perTick, tick);
        this.hp = state.hp();
        this.hpUpdatedAt = state.since();
        if (travelArrivesAt != null && !now.isBefore(travelArrivesAt)) {
            this.locationProvinceId = travelToProvinceId;
            this.travelToProvinceId = null;
            this.travelArrivesAt = null;
        }
    }

    /** HP no instante pedido, sem alterar o que está gravado. */
    public Energy.State energyAt(OffsetDateTime now, int maxHp, int perTick, Duration tick) {
        return Energy.regenerate(hp, hpUpdatedAt, now, maxHp, perTick, tick);
    }

    /** Onde o jogador está no instante pedido (a viagem conta só depois da chegada). */
    public String locationAt(OffsetDateTime now) {
        return isTravelingAt(now) || travelArrivesAt == null ? locationProvinceId : travelToProvinceId;
    }

    public boolean isTravelingAt(OffsetDateTime now) {
        return travelArrivesAt != null && now.isBefore(travelArrivesAt);
    }

    /** Usa pílulas depois de {@link #settle}: 1 pílula = 1 HP. */
    public void usePills(int amount, int maxHp, OffsetDateTime now) {
        if (amount < 1 || amount > pills) {
            throw new IllegalArgumentException("Quantidade de pílulas inválida");
        }
        this.pills -= amount;
        this.hp = Math.min(maxHp, hp + amount);
        if (hp == maxHp) {
            this.hpUpdatedAt = now;
        }
        this.pillUsedAt = now;
    }

    public void addPills(int amount) {
        this.pills += amount;
    }

    /** Começa uma viagem depois de {@link #settle}, já pagando o custo. */
    public void startTravel(String provinceId, OffsetDateTime arrivesAt, long cost) {
        if (cost > money) {
            throw new IllegalArgumentException("Dinheiro insuficiente");
        }
        this.money -= cost;
        this.travelToProvinceId = provinceId;
        this.travelArrivesAt = arrivesAt;
    }

    public void gainXp(long amount, int xpPerLevel) {
        Progression.Level next = Progression.gain(level, xp, amount, xpPerLevel);
        this.level = next.level();
        this.xp = next.xp();
    }

    /** Gasta HP depois de {@link #settle}. */
    public void spendHp(int amount) {
        if (amount > hp) {
            throw new IllegalArgumentException("HP insuficiente");
        }
        this.hp -= amount;
    }

    public void earn(long amount) {
        this.money += amount;
    }

    public void pay(long amount) {
        if (amount > money) {
            throw new IllegalArgumentException("Dinheiro insuficiente");
        }
        this.money -= amount;
    }

    public void spendDiamonds(int amount) {
        if (amount > diamonds) {
            throw new IllegalArgumentException("Diamantes insuficientes");
        }
        this.diamonds -= amount;
    }

    public void takeJob(String factoryId) {
        this.jobFactoryId = factoryId;
    }

    public void leaveJob() {
        this.jobFactoryId = null;
    }

    public String getJobFactoryId() {
        return jobFactoryId;
    }

    public long stock(Resource resource) {
        return switch (resource) {
            case COURO -> stockCouro;
            case TRM -> stockTrm;
            case PETROLEO -> stockPetroleo;
            case OURO -> stockOuro;
        };
    }

    /** Total guardado no armazém, somando todos os recursos. */
    public long stockTotal() {
        return stockCouro + stockTrm + stockPetroleo + stockOuro;
    }

    public void store(Resource resource, long units) {
        switch (resource) {
            case COURO -> stockCouro += units;
            case TRM -> stockTrm += units;
            case PETROLEO -> stockPetroleo += units;
            case OURO -> stockOuro += units;
        }
    }

    public OffsetDateTime getPillUsedAt() {
        return pillUsedAt;
    }

    public String getTravelToProvinceId() {
        return travelToProvinceId;
    }

    public OffsetDateTime getTravelArrivesAt() {
        return travelArrivesAt;
    }

    public String getWorldId() {
        return worldId;
    }

    public String getAccountId() {
        return accountId;
    }

    public int getLevel() {
        return level;
    }

    public long getXp() {
        return xp;
    }

    public int getHp() {
        return hp;
    }

    public OffsetDateTime getHpUpdatedAt() {
        return hpUpdatedAt;
    }

    public long getMoney() {
        return money;
    }

    public int getDiamonds() {
        return diamonds;
    }

    public int getPills() {
        return pills;
    }

    public String getCitizenshipCountryId() {
        return citizenshipCountryId;
    }

    public String getLocationProvinceId() {
        return locationProvinceId;
    }

    public OffsetDateTime getJoinedAt() {
        return joinedAt;
    }

    public OffsetDateTime getLeftAt() {
        return leftAt;
    }
}
