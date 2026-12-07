package com.warzation.domain.politics;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Movimento do caixa do partido, visível a todos os membros. */
@Entity
@Table(name = "party_ledger")
public class PartyLedgerEntry {

    public static final String DONATION = "DOACAO";
    public static final String WITHDRAWAL = "SAQUE";
    public static final String DISSOLUTION = "DISSOLUCAO";
    public static final String SALARY = "SALARIO";
    public static final String BUILDING = "PREDIO";
    public static final String HQ_MOVE = "SEDE";

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "party_id", nullable = false, length = 36)
    private String partyId;

    @Column(name = "account_id", nullable = false, length = 50)
    private String accountId;

    @Column(name = "kind", nullable = false, length = 20)
    private String kind;

    @Column(name = "amount", nullable = false)
    private long amount;

    @Column(name = "at", nullable = false, updatable = false)
    private OffsetDateTime at;

    protected PartyLedgerEntry() {
    }

    public PartyLedgerEntry(String partyId, String accountId, String kind, long amount, OffsetDateTime at) {
        this.id = UUID.randomUUID().toString();
        this.partyId = partyId;
        this.accountId = accountId;
        this.kind = kind;
        this.amount = amount;
        this.at = at;
    }

    public String getAccountId() {
        return accountId;
    }

    public String getKind() {
        return kind;
    }

    public long getAmount() {
        return amount;
    }

    public OffsetDateTime getAt() {
        return at;
    }
}
