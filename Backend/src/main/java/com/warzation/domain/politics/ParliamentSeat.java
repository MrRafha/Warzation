package com.warzation.domain.politics;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;

/** Cadeira do parlamento em vigor; sem ocupante, está vaga (Docs/01, seção 8.4). */
@Entity
@Table(name = "parliament_seats")
@IdClass(ParliamentSeat.Key.class)
public class ParliamentSeat {

    @Id
    @Column(name = "world_id", nullable = false, length = 36)
    private String worldId;

    @Id
    @Column(name = "country_id", nullable = false, length = 10)
    private String countryId;

    @Id
    @Column(name = "seat_no", nullable = false)
    private int seatNo;

    @Column(name = "party_id", nullable = false, length = 36)
    private String partyId;

    @Column(name = "account_id", length = 50)
    private String accountId;

    protected ParliamentSeat() {
    }

    public ParliamentSeat(String worldId, String countryId, int seatNo, String partyId) {
        this.worldId = worldId;
        this.countryId = countryId;
        this.seatNo = seatNo;
        this.partyId = partyId;
    }

    public void occupy(String accountId) {
        this.accountId = accountId;
    }

    public String getCountryId() {
        return countryId;
    }

    public int getSeatNo() {
        return seatNo;
    }

    public String getPartyId() {
        return partyId;
    }

    public String getAccountId() {
        return accountId;
    }

    public static class Key implements Serializable {
        private String worldId;
        private String countryId;
        private int seatNo;

        protected Key() {
        }

        public Key(String worldId, String countryId, int seatNo) {
            this.worldId = worldId;
            this.countryId = countryId;
            this.seatNo = seatNo;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && Objects.equals(worldId, key.worldId)
                    && Objects.equals(countryId, key.countryId) && seatNo == key.seatNo;
        }

        @Override
        public int hashCode() {
            return Objects.hash(worldId, countryId, seatNo);
        }
    }
}
