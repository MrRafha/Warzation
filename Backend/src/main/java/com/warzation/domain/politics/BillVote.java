package com.warzation.domain.politics;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.OffsetDateTime;
import java.util.Objects;

/** Voto sim ou não num projeto; não muda. */
@Entity
@Table(name = "bill_votes")
@IdClass(BillVote.Key.class)
public class BillVote {

    @Id
    @Column(name = "bill_id", nullable = false, length = 36)
    private String billId;

    @Id
    @Column(name = "voter_account_id", nullable = false, length = 50)
    private String voterAccountId;

    @Column(name = "approve", nullable = false)
    private boolean approve;

    @Column(name = "voted_at", nullable = false, updatable = false)
    private OffsetDateTime votedAt;

    protected BillVote() {
    }

    public BillVote(String billId, String voterAccountId, boolean approve, OffsetDateTime votedAt) {
        this.billId = billId;
        this.voterAccountId = voterAccountId;
        this.approve = approve;
        this.votedAt = votedAt;
    }

    public String getBillId() {
        return billId;
    }

    public String getVoterAccountId() {
        return voterAccountId;
    }

    public boolean isApprove() {
        return approve;
    }

    public static class Key implements Serializable {
        private String billId;
        private String voterAccountId;

        protected Key() {
        }

        public Key(String billId, String voterAccountId) {
            this.billId = billId;
            this.voterAccountId = voterAccountId;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && Objects.equals(billId, key.billId)
                    && Objects.equals(voterAccountId, key.voterAccountId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(billId, voterAccountId);
        }
    }
}
