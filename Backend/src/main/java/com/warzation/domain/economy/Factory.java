package com.warzation.domain.economy;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/** Fábrica de um jogador numa província (Docs/01, seção 5.2). */
@Entity
@Table(name = "factories")
public class Factory {

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    /** Nulo na fábrica do Estado. */
    @Column(name = "owner_account_id", length = 50)
    private String ownerAccountId;

    @Column(name = "province_id", nullable = false, length = 50)
    private String provinceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "factory_type", nullable = false, length = 20)
    private FactoryType type;

    @Column(name = "level", nullable = false)
    private int level;

    @Enumerated(EnumType.STRING)
    @Column(name = "wage_mode", nullable = false, length = 10)
    private WageMode wageMode;

    /** Reais por turno (FIXED) ou porcentagem de 0 a 100 (PERCENT). */
    @Column(name = "wage_value", nullable = false)
    private long wageValue;

    /** Caixa de onde sai o salário fixo. */
    @Column(name = "cash", nullable = false)
    private long cash;

    /** XP juntada desde o último nível; subir de nível gasta. */
    @Column(name = "xp", nullable = false)
    private long xp;

    /** Nome dado pelo dono; nulo nas antigas e na do Estado (a tela usa o automático). */
    @Column(name = "name", length = 40)
    private String name;

    /** Quando o ícone mudou pela última vez; nulo sem ícone. */
    @Column(name = "icon_at")
    private OffsetDateTime iconAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected Factory() {
    }

    public Factory(String id, String worldId, String ownerAccountId, String provinceId, FactoryType type, WageMode wageMode,
            long wageValue, OffsetDateTime createdAt) {
        this.id = id;
        this.worldId = worldId;
        this.ownerAccountId = ownerAccountId;
        this.provinceId = provinceId;
        this.type = type;
        this.level = 1;
        this.wageMode = wageMode;
        this.wageValue = wageValue;
        this.createdAt = createdAt;
    }

    /**
     * Fábrica do Estado: sem dono, criada com o mundo, uma por província.
     * Ninguém mexe no salário, no caixa ou no nível, e ela não vai a leilão.
     */
    public static Factory ofState(String id, String worldId, String provinceId, FactoryType type, int level,
            int workerPercent, OffsetDateTime createdAt) {
        Factory factory = new Factory(id, worldId, null, provinceId, type, WageMode.PERCENT, workerPercent, createdAt);
        factory.level = level;
        return factory;
    }

    public boolean isState() {
        return ownerAccountId == null;
    }

    public boolean isOwnedBy(String accountId) {
        return ownerAccountId != null && ownerAccountId.equals(accountId);
    }

    public void setWage(WageMode mode, long value) {
        this.wageMode = mode;
        this.wageValue = value;
    }

    public void deposit(long amount) {
        this.cash += amount;
    }

    public void withdraw(long amount) {
        if (amount > cash) {
            throw new IllegalArgumentException("Caixa insuficiente");
        }
        this.cash -= amount;
    }

    /** Vendida no leilão: troca de dono com o cofre e os trabalhadores. */
    public void sellTo(String accountId) {
        this.ownerAccountId = accountId;
    }

    /** Sobe um nível gastando a XP pedida. */
    public void levelUp(long xpCost) {
        if (xpCost > xp) {
            throw new IllegalArgumentException("XP insuficiente");
        }
        this.xp -= xpCost;
        this.level++;
    }

    public void gainXp(long amount) {
        this.xp += Math.max(0, amount);
    }

    public void rename(String name) {
        this.name = name;
    }

    public void iconChanged(OffsetDateTime at) {
        this.iconAt = at;
    }

    public long getXp() {
        return xp;
    }

    public String getName() {
        return name;
    }

    public OffsetDateTime getIconAt() {
        return iconAt;
    }

    public String getId() {
        return id;
    }

    public String getWorldId() {
        return worldId;
    }

    public String getOwnerAccountId() {
        return ownerAccountId;
    }

    public String getProvinceId() {
        return provinceId;
    }

    public FactoryType getType() {
        return type;
    }

    public int getLevel() {
        return level;
    }

    public WageMode getWageMode() {
        return wageMode;
    }

    public long getWageValue() {
        return wageValue;
    }

    public long getCash() {
        return cash;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
