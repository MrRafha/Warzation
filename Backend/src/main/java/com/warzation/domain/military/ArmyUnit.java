package com.warzation.domain.military;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;

/**
 * Quantas unidades de um tipo o jogador tem no exército principal, que luta,
 * e na reserva, que repõe as baixas (Docs/01, seção 9.1).
 */
@Entity
@Table(name = "army_units")
@IdClass(ArmyUnit.Key.class)
public class ArmyUnit {

    @Id
    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Id
    @Column(name = "account_id", nullable = false, length = 50)
    private String accountId;

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "unit", nullable = false, length = 20)
    private UnitType unit;

    @Column(name = "main_count", nullable = false)
    private long main;

    @Column(name = "reserve_count", nullable = false)
    private long reserve;

    protected ArmyUnit() {
    }

    public ArmyUnit(String worldId, String accountId, UnitType unit) {
        this.worldId = worldId;
        this.accountId = accountId;
        this.unit = unit;
    }

    public void add(long toMain, long toReserve) {
        if (main + toMain < 0 || reserve + toReserve < 0) {
            throw new IllegalArgumentException("Unidades insuficientes");
        }
        main += toMain;
        reserve += toReserve;
    }

    public UnitType getUnit() {
        return unit;
    }

    public long getMain() {
        return main;
    }

    public long getReserve() {
        return reserve;
    }

    public static class Key implements Serializable {
        private String worldId;
        private String accountId;
        private UnitType unit;

        protected Key() {
        }

        public Key(String worldId, String accountId, UnitType unit) {
            this.worldId = worldId;
            this.accountId = accountId;
            this.unit = unit;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && Objects.equals(worldId, key.worldId)
                    && Objects.equals(accountId, key.accountId) && unit == key.unit;
        }

        @Override
        public int hashCode() {
            return Objects.hash(worldId, accountId, unit);
        }
    }
}
