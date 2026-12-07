package com.warzation.domain.world;

import com.warzation.domain.economy.Resource;
import com.warzation.domain.province.BuildingType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

/** Província de um mundo, copiada do cenário, com o país dono. */
@Entity
@Table(name = "world_provinces")
@IdClass(WorldKey.class)
public class WorldProvince {

    @Id
    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Id
    @Column(name = "id", nullable = false, length = 50)
    private String id;

    @Column(name = "scenario_id", nullable = false, length = 50)
    private String scenarioId;

    @Column(name = "country_id", nullable = false, length = 10)
    private String countryId;

    /**
     * Dia do mundo a que se referem as cotas usadas abaixo. Num dia novo, o uso
     * volta a zero na primeira leitura: a virada não precisa tocar nas linhas.
     */
    @Column(name = "quota_day", nullable = false)
    private long quotaDay;

    @Column(name = "quota_used_couro", nullable = false)
    private long usedCouro;

    @Column(name = "quota_used_trm", nullable = false)
    private long usedTrm;

    @Column(name = "quota_used_petroleo", nullable = false)
    private long usedPetroleo;

    @Column(name = "quota_used_ouro", nullable = false)
    private long usedOuro;

    /** Diamantes dados pelas fábricas de diamante no dia (cota própria). */
    @Column(name = "quota_used_diamante", nullable = false)
    private long usedDiamante;

    // Prédios (Docs/01, seção 7.1).
    @Column(name = "building_escola", nullable = false)
    private int escolas;

    @Column(name = "building_base_militar", nullable = false)
    private int basesMilitares;

    @Column(name = "building_estrada", nullable = false)
    private int estradas;

    @Column(name = "building_hospital", nullable = false)
    private int hospitais;

    // Tesouro da província: paga os prédios; vem de impostos e doações.
    @Column(name = "treasury_money", nullable = false)
    private long treasuryMoney;

    @Column(name = "treasury_couro", nullable = false)
    private long treasuryCouro;

    @Column(name = "treasury_trm", nullable = false)
    private long treasuryTrm;

    @Column(name = "treasury_petroleo", nullable = false)
    private long treasuryPetroleo;

    @Column(name = "treasury_ouro", nullable = false)
    private long treasuryOuro;

    protected WorldProvince() {
    }

    /** Transferência por lei (Docs/01, seção 8.7): prédios, tesouro e fábricas vão junto. */
    public void transferTo(String countryId) {
        this.countryId = countryId;
    }

    public WorldProvince(String worldId, String scenarioId, String id, String countryId) {
        this.worldId = worldId;
        this.scenarioId = scenarioId;
        this.id = id;
        this.countryId = countryId;
    }

    /** Quanto do recurso já foi produzido na província no dia {@code day}. */
    public long quotaUsed(Resource resource, long day) {
        if (day != quotaDay) {
            return 0;
        }
        return switch (resource) {
            case COURO -> usedCouro;
            case TRM -> usedTrm;
            case PETROLEO -> usedPetroleo;
            case OURO -> usedOuro;
        };
    }

    /** Diamantes já dados na província no dia {@code day}. */
    public long diamondQuotaUsed(long day) {
        return day == quotaDay ? usedDiamante : 0;
    }

    /** Registra diamantes dados no dia; chamado com a linha bloqueada. */
    public void consumeDiamondQuota(long day, long diamonds) {
        startDay(day);
        usedDiamante += diamonds;
    }

    private void startDay(long day) {
        if (day != quotaDay) {
            quotaDay = day;
            usedCouro = 0;
            usedTrm = 0;
            usedPetroleo = 0;
            usedOuro = 0;
            usedDiamante = 0;
        }
    }

    /** Registra produção no dia; chamado com a linha bloqueada. */
    public void consumeQuota(Resource resource, long day, long units) {
        startDay(day);
        switch (resource) {
            case COURO -> usedCouro += units;
            case TRM -> usedTrm += units;
            case PETROLEO -> usedPetroleo += units;
            case OURO -> usedOuro += units;
        }
    }

    public int buildings(BuildingType type) {
        return switch (type) {
            case ESCOLA -> escolas;
            case BASE_MILITAR -> basesMilitares;
            case ESTRADA -> estradas;
            case HOSPITAL -> hospitais;
        };
    }

    public void addBuildings(BuildingType type, int count) {
        switch (type) {
            case ESCOLA -> escolas += count;
            case BASE_MILITAR -> basesMilitares += count;
            case ESTRADA -> estradas += count;
            case HOSPITAL -> hospitais += count;
        }
    }

    public long treasuryMoney() {
        return treasuryMoney;
    }

    public long treasury(Resource resource) {
        return switch (resource) {
            case COURO -> treasuryCouro;
            case TRM -> treasuryTrm;
            case PETROLEO -> treasuryPetroleo;
            case OURO -> treasuryOuro;
        };
    }

    /** Muda o tesouro; valores negativos gastam. Chamado com a linha bloqueada. */
    public void changeTreasury(long money, java.util.Map<Resource, Long> resources) {
        if (treasuryMoney + money < 0) {
            throw new IllegalArgumentException("Tesouro insuficiente");
        }
        for (java.util.Map.Entry<Resource, Long> entry : resources.entrySet()) {
            if (treasury(entry.getKey()) + entry.getValue() < 0) {
                throw new IllegalArgumentException("Tesouro insuficiente");
            }
        }
        treasuryMoney += money;
        resources.forEach((resource, amount) -> {
            switch (resource) {
                case COURO -> treasuryCouro += amount;
                case TRM -> treasuryTrm += amount;
                case PETROLEO -> treasuryPetroleo += amount;
                case OURO -> treasuryOuro += amount;
            }
        });
    }

    public String getWorldId() {
        return worldId;
    }

    public String getId() {
        return id;
    }

    public String getCountryId() {
        return countryId;
    }
}
