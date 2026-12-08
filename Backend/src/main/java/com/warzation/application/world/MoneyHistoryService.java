package com.warzation.application.world;

import com.warzation.application.player.Player;
import com.warzation.application.rules.GameRules;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Histórico econômico de 48 horas (Docs/06, T4): cada entrada e saída de dinheiro, com o motivo. */
@Service
public class MoneyHistoryService {

    /** Janela da tela e quanto o histórico guarda (horas do jogo). */
    static final int WINDOW_HOURS = 48;
    static final int KEEP_HOURS = 72;

    private final JdbcTemplate jdbc;
    private final WorldPlayerRepository players;
    private final GameRules rules;
    private final Clock clock;

    public MoneyHistoryService(JdbcTemplate jdbc, WorldPlayerRepository players, GameRules rules, Clock clock) {
        this.jdbc = jdbc;
        this.players = players;
        this.rules = rules;
        this.clock = clock;
    }

    /** Um movimento: {@code amount} positivo entra, negativo sai; {@code balance} é o saldo depois dele. */
    public record Move(String reason, long amount, long balance, OffsetDateTime at) {
    }

    public record History(long balance, long totalIn, long totalOut, OffsetDateTime since, List<Move> moves) {
    }

    @Transactional(readOnly = true)
    public History history(Player player, String worldId) {
        WorldPlayer me = players.findById(new WorldPlayerKey(worldId, player.id()))
                .filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
        OffsetDateTime since = OffsetDateTime.now(clock).minus(rules.gameMinutes(WINDOW_HOURS * 60L));
        List<Move> moves = jdbc.query("SELECT reason, amount, balance, moved_at FROM money_moves"
                + " WHERE world_id = ? AND account_id = ? AND moved_at >= ? ORDER BY moved_at DESC, seq DESC",
                (rs, i) -> new Move(rs.getString(1), rs.getLong(2), rs.getLong(3),
                        rs.getObject(4, OffsetDateTime.class)),
                worldId, player.id(), since);
        long in = moves.stream().mapToLong(Move::amount).filter(a -> a > 0).sum();
        long out = -moves.stream().mapToLong(Move::amount).filter(a -> a < 0).sum();
        return new History(me.getMoney(), in, out, since, moves);
    }

    /** Apaga o que passou do tempo de guarda (o tique do relógio chama). */
    @Transactional
    public int pruneOld() {
        OffsetDateTime before = OffsetDateTime.now(clock).minus(rules.gameMinutes(KEEP_HOURS * 60L));
        return jdbc.update("DELETE FROM money_moves WHERE moved_at < ?", before);
    }
}
