package com.warzation.domain.world;

import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Grava no histórico econômico (Docs/06, T4) os movimentos de dinheiro do
 * jogador quando ele é salvo, na mesma transação. O saldo de cada linha é o
 * saldo depois do movimento, contado de trás para frente a partir do atual.
 */
@Component
public class MoneyLedgerListener {

    /** Desempate da ordem dentro do mesmo instante. */
    private static final AtomicLong SEQ = new AtomicLong(System.currentTimeMillis() * 1000);

    private final ObjectProvider<JdbcTemplate> jdbc;
    private final ObjectProvider<Clock> clock;

    public MoneyLedgerListener(ObjectProvider<JdbcTemplate> jdbc, ObjectProvider<Clock> clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @PrePersist
    @PreUpdate
    void record(WorldPlayer player) {
        List<MoneyMove> moves = player.drainMoneyMoves();
        if (moves.isEmpty()) {
            return;
        }
        OffsetDateTime now = OffsetDateTime.now(clock.getObject());
        long[] balances = new long[moves.size()];
        long balance = player.getMoney();
        for (int i = moves.size() - 1; i >= 0; i--) {
            balances[i] = balance;
            balance -= moves.get(i).amount();
        }
        JdbcTemplate template = jdbc.getObject();
        for (int i = 0; i < moves.size(); i++) {
            MoneyMove move = moves.get(i);
            template.update("INSERT INTO money_moves (id, world_id, account_id, reason, amount, balance, moved_at, seq)"
                    + " VALUES (?, ?, ?, ?, ?, ?, ?, ?)", UUID.randomUUID().toString(), player.getWorldId(),
                    player.getAccountId(), move.reason(), move.amount(), balances[i], now, SEQ.incrementAndGet());
        }
    }
}
