package com.warzation.domain.military;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/**
 * Guerra (Docs/01, seção 9.3): preparação, luta até {@code endsAt} e
 * resultado pela soma do dano de cada lado.
 */
@Entity
@Table(name = "wars")
public class War {

    /** OPERACAO: operação militar da província, sempre aberta, sem efeito no mapa (Docs/01, seção 9.4). */
    /** REVOLTA: rebeldes (ATAQUE) contra o governo (DEFESA) do mesmo país (Docs/01, seção 9.5). */
    /** INDEPENDENCIA: rebeldes (ATAQUE) da província contra o Estado (DEFESA) (Docs/01, seção 9.6). */
    /** EVENTO: guerra de evento aberta pelo admin, sem efeito no mapa, de qualquer lugar (Docs/01, seção 9.4). */
    public enum Kind { CONQUISTA, OPERACAO, REVOLTA, INDEPENDENCIA, EVENTO }

    public enum Side { ATAQUE, DEFESA }

    /**
     * ATAQUE: o atacante venceu; DEFESA: o defensor resistiu; EMPATE: forças
     * iguais no fim (vale como cessar-fogo); CESSAR_FOGO: assinado pelos dois
     * lados antes do fim; SEM_EFEITO: anulada.
     */
    public enum Result { ATAQUE, DEFESA, EMPATE, SEM_EFEITO, CESSAR_FOGO }

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, length = 20)
    private Kind kind;

    @Column(name = "attacker_country_id", nullable = false, length = 10)
    private String attackerCountryId;

    @Column(name = "defender_country_id", nullable = false, length = 10)
    private String defenderCountryId;

    @Column(name = "attacker_province_id", nullable = false, length = 50)
    private String attackerProvinceId;

    @Column(name = "target_province_id", nullable = false, length = 50)
    private String targetProvinceId;

    @Column(name = "declared_at", nullable = false)
    private OffsetDateTime declaredAt;

    @Column(name = "starts_at", nullable = false)
    private OffsetDateTime startsAt;

    @Column(name = "ends_at", nullable = false)
    private OffsetDateTime endsAt;

    @Column(name = "attack_damage", nullable = false)
    private long attackDamage;

    @Column(name = "defense_damage", nullable = false)
    private long defenseDamage;

    @Column(name = "closed_at")
    private OffsetDateTime closedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "result", length = 20)
    private Result result;

    protected War() {
    }

    public War(String id, String worldId, Kind kind, String attackerCountryId, String defenderCountryId,
            String attackerProvinceId, String targetProvinceId, OffsetDateTime declaredAt, OffsetDateTime startsAt,
            OffsetDateTime endsAt) {
        this.id = id;
        this.worldId = worldId;
        this.kind = kind;
        this.attackerCountryId = attackerCountryId;
        this.defenderCountryId = defenderCountryId;
        this.attackerProvinceId = attackerProvinceId;
        this.targetProvinceId = targetProvinceId;
        this.declaredAt = declaredAt;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
    }

    public void hit(Side side, long damage) {
        if (side == Side.ATAQUE) {
            attackDamage += damage;
        } else {
            defenseDamage += damage;
        }
    }

    /** Proposta de cessar-fogo pendente: o país que propôs e quem propôs (Docs/01, seção 9.4). */
    @Column(name = "ceasefire_country_id", length = 10)
    private String ceasefireCountryId;

    @Column(name = "ceasefire_account_id", length = 50)
    private String ceasefireAccountId;

    @Column(name = "ceasefire_at")
    private OffsetDateTime ceasefireAt;

    public void proposeCeasefire(String countryId, String accountId, OffsetDateTime at) {
        this.ceasefireCountryId = countryId;
        this.ceasefireAccountId = accountId;
        this.ceasefireAt = at;
    }

    public void clearCeasefire() {
        proposeCeasefire(null, null, null);
    }

    public String getCeasefireCountryId() {
        return ceasefireCountryId;
    }

    public String getCeasefireAccountId() {
        return ceasefireAccountId;
    }

    public OffsetDateTime getCeasefireAt() {
        return ceasefireAt;
    }

    public void close(Result result, OffsetDateTime at) {
        this.result = result;
        this.closedAt = at;
    }

    public boolean isActiveAt(OffsetDateTime at) {
        return closedAt == null && !at.isBefore(startsAt) && at.isBefore(endsAt);
    }

    /** Lado de quem está em guerra com o país; nulo se não é parte. */
    public Side sideOf(String countryId) {
        return attackerCountryId.equals(countryId) ? Side.ATAQUE
                : defenderCountryId.equals(countryId) ? Side.DEFESA : null;
    }

    public String getId() {
        return id;
    }

    public String getWorldId() {
        return worldId;
    }

    public Kind getKind() {
        return kind;
    }

    public String getAttackerCountryId() {
        return attackerCountryId;
    }

    public String getDefenderCountryId() {
        return defenderCountryId;
    }

    public String getAttackerProvinceId() {
        return attackerProvinceId;
    }

    public String getTargetProvinceId() {
        return targetProvinceId;
    }

    public OffsetDateTime getDeclaredAt() {
        return declaredAt;
    }

    public OffsetDateTime getStartsAt() {
        return startsAt;
    }

    public OffsetDateTime getEndsAt() {
        return endsAt;
    }

    public long getAttackDamage() {
        return attackDamage;
    }

    public long getDefenseDamage() {
        return defenseDamage;
    }

    public OffsetDateTime getClosedAt() {
        return closedAt;
    }

    public Result getResult() {
        return result;
    }
}
