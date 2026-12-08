package com.warzation.domain.military;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

/** Dados da guerra de evento (Docs/01, seção 9.4): a guerra em si é a linha de {@code wars} com kind EVENTO. */
@Entity
@Table(name = "war_events")
public class WarEvent {

    @Id
    @Column(name = "war_id", nullable = false, length = 36)
    private String warId;

    @Column(name = "name", nullable = false, length = 80)
    private String name;

    @Column(name = "attack_label", nullable = false, length = 40)
    private String attackLabel;

    @Column(name = "defense_label", nullable = false, length = 40)
    private String defenseLabel;

    @Column(name = "xp_multiplier", nullable = false)
    private int xpMultiplier;

    @Column(name = "prize_money", nullable = false)
    private long prizeMoney;

    @Column(name = "prize_paid_at")
    private OffsetDateTime prizePaidAt;

    protected WarEvent() {
    }

    public WarEvent(String warId, String name, String attackLabel, String defenseLabel, int xpMultiplier,
            long prizeMoney) {
        this.warId = warId;
        this.name = name;
        this.attackLabel = attackLabel;
        this.defenseLabel = defenseLabel;
        this.xpMultiplier = xpMultiplier;
        this.prizeMoney = prizeMoney;
    }

    public String getWarId() {
        return warId;
    }

    public String getName() {
        return name;
    }

    public String getAttackLabel() {
        return attackLabel;
    }

    public String getDefenseLabel() {
        return defenseLabel;
    }

    public int getXpMultiplier() {
        return xpMultiplier;
    }

    public long getPrizeMoney() {
        return prizeMoney;
    }

    public OffsetDateTime getPrizePaidAt() {
        return prizePaidAt;
    }

    public void prizePaid(OffsetDateTime at) {
        this.prizePaidAt = at;
    }
}
