package com.warzation.application.world;

import com.warzation.application.CommandConflictException;
import com.warzation.application.InvalidCommandException;
import com.warzation.application.ResourceNotFoundException;
import com.warzation.application.player.Player;
import com.warzation.application.rules.GameRules;
import com.warzation.domain.military.War;
import com.warzation.domain.world.WorldCommand;
import com.warzation.domain.world.WorldCommandRepository;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sala da guerra (Docs/06, T2): lista de danos com pódio, dano por partido,
 * gráfico de dano por hora e o chat da guerra.
 */
@Service
public class WarRoomService {

    /** Mensagens do chat da guerra que a sala mostra. */
    static final int CHAT_HISTORY = 50;

    private final JdbcTemplate jdbc;
    private final WorldPlayerRepository players;
    private final WorldCommandRepository commands;
    private final GameRules rules;
    private final Clock clock;

    public WarRoomService(JdbcTemplate jdbc, WorldPlayerRepository players, WorldCommandRepository commands,
            GameRules rules, Clock clock) {
        this.jdbc = jdbc;
        this.players = players;
        this.commands = commands;
        this.rules = rules;
        this.clock = clock;
    }

    public record Fighter(String accountId, String name, String partyAcronym, War.Side side, long damage, int hits) {
    }

    /** Dano de um partido num lado; {@code partyId} nulo junta quem não tem partido. */
    public record PartyDamage(String partyId, String name, String acronym, War.Side side, long damage, int fighters) {
    }

    /** Dano de cada lado numa hora (começo da hora, UTC). */
    public record Hour(OffsetDateTime hour, long attack, long defense) {
    }

    public record Message(String id, PoliticsView.Person author, String body, OffsetDateTime postedAt,
            boolean reportedByMe) {
    }

    /** Mensagem do chat de guerra na moderação do admin. */
    public record ModerationLine(String id, String warId, String authorId, String authorName, String body,
            OffsetDateTime postedAt, int reports) {
    }

    public record Chat(boolean open, OffsetDateTime nextPostAt, List<Message> messages) {
    }

    public record Room(String warId, List<Fighter> fighters, List<PartyDamage> parties, List<Hour> hours,
            Chat chat) {
    }

    public record RoomResult(UUID commandId, WorldCommandResult.Status status, Room room) {
    }

    /** Soma o dano do golpe na hora em que saiu. A guerra está travada por quem chama. */
    public void recordDamage(String warId, War.Side side, long damage, OffsetDateTime at) {
        if (damage <= 0) {
            return;
        }
        OffsetDateTime hour = at.withOffsetSameInstant(ZoneOffset.UTC).truncatedTo(ChronoUnit.HOURS);
        int updated = jdbc.update("UPDATE war_damage_hours SET damage = damage + ? "
                + "WHERE war_id = ? AND hour_start = ? AND side = ?", damage, warId, hour, side.name());
        if (updated == 0) {
            jdbc.update("INSERT INTO war_damage_hours (war_id, hour_start, side, damage) VALUES (?, ?, ?, ?)",
                    warId, hour, side.name(), damage);
        }
    }

    @Transactional(readOnly = true)
    public Room room(Player player, String worldId, String warId) {
        requireActive(worldId, player.id());
        boolean open = requireWar(worldId, warId);
        return view(worldId, warId, open, player.id(), OffsetDateTime.now(clock));
    }

    @Transactional
    public RoomResult post(Player player, UUID commandId, String worldId, String warId, String body) {
        String text = body == null ? "" : body.strip();
        String argument = warId + ":" + text.hashCode();
        Optional<WorldCommand> previous = commands.findById(commandId);
        if (previous.isPresent()) {
            if (!previous.get().sameAction(player.id(), WorldCommand.WAR_CHAT_POST, worldId, argument)) {
                throw new CommandConflictException("O commandId " + commandId + " já foi usado por outro comando");
            }
            return new RoomResult(commandId, WorldCommandResult.Status.DUPLICATE, room(player, worldId, warId));
        }
        requireActive(worldId, player.id());
        boolean open = requireWar(worldId, warId);
        var politics = rules.politics();
        if (text.isEmpty() || text.length() > politics.chatMessageMax()) {
            throw new InvalidCommandException("Comando inválido",
                    Map.of("body", "de 1 a " + politics.chatMessageMax() + " caracteres"));
        }
        if (!open) {
            throw new WorldRuleException(WorldRuleException.Reason.WAR_NOT_ACTIVE,
                    "A guerra acabou: o chat está fechado");
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (nextPostAt(warId, player.id(), now) != null) {
            throw new WorldRuleException(WorldRuleException.Reason.CHAT_COOLDOWN,
                    "Espere " + politics.chatCooldownSeconds() + " segundos entre mensagens");
        }
        jdbc.update("INSERT INTO war_chat_messages (id, world_id, war_id, author_account_id, body, posted_at)"
                + " VALUES (?, ?, ?, ?, ?, ?)", commandId.toString(), worldId, warId, player.id(), text, now);
        commands.save(WorldCommand.action(commandId, player.id(), WorldCommand.WAR_CHAT_POST, worldId, argument,
                now));
        return new RoomResult(commandId, WorldCommandResult.Status.APPLIED,
                view(worldId, warId, true, player.id(), now));
    }

    private Room view(String worldId, String warId, boolean open, String viewerId, OffsetDateTime now) {
        // Partido de cada lutador: o atual (quem trocou de partido leva o dano junto).
        Map<String, String[]> partyOf = new LinkedHashMap<>();
        List<Fighter> fighters = jdbc.query("SELECT wp.account_id, a.name, p.acronym, wp.side, wp.damage, wp.hits,"
                + " p.id, p.name FROM war_participants wp"
                + " LEFT JOIN accounts a ON a.id = wp.account_id"
                + " LEFT JOIN world_players pl ON pl.world_id = ? AND pl.account_id = wp.account_id"
                + " LEFT JOIN parties p ON p.id = pl.party_id AND p.dissolved_at IS NULL"
                + " WHERE wp.war_id = ? ORDER BY wp.damage DESC, wp.account_id",
                (rs, i) -> {
                    if (rs.getString(7) != null) {
                        partyOf.put(rs.getString(1), new String[] {rs.getString(7), rs.getString(8), rs.getString(3)});
                    }
                    return new Fighter(rs.getString(1), rs.getString(2), rs.getString(3),
                            War.Side.valueOf(rs.getString(4)), rs.getLong(5), rs.getInt(6));
                },
                worldId, warId);

        Map<String, long[]> sums = new LinkedHashMap<>();
        Map<String, String[]> labels = new LinkedHashMap<>();
        for (Fighter fighter : fighters) {
            String[] party = partyOf.get(fighter.accountId());
            String key = fighter.side() + ":" + (party == null ? "" : party[0]);
            sums.computeIfAbsent(key, k -> new long[2]);
            sums.get(key)[0] += fighter.damage();
            sums.get(key)[1]++;
            labels.putIfAbsent(key, party == null ? new String[] {null, "Sem partido", null} : party);
        }
        List<PartyDamage> parties = new ArrayList<>();
        sums.forEach((key, sum) -> {
            String[] label = labels.get(key);
            parties.add(new PartyDamage(label[0], label[1], label[2], War.Side.valueOf(key.split(":", 2)[0]),
                    sum[0], (int) sum[1]));
        });
        parties.sort(Comparator.comparingLong(PartyDamage::damage).reversed());

        Map<OffsetDateTime, long[]> byHour = new java.util.TreeMap<>();
        jdbc.query("SELECT hour_start, side, damage FROM war_damage_hours WHERE war_id = ?", rs -> {
            OffsetDateTime hour = rs.getObject(1, OffsetDateTime.class).withOffsetSameInstant(ZoneOffset.UTC);
            long[] pair = byHour.computeIfAbsent(hour, h -> new long[2]);
            pair["ATAQUE".equals(rs.getString(2)) ? 0 : 1] += rs.getLong(3);
        }, warId);
        List<Hour> hours = byHour.entrySet().stream()
                .map(e -> new Hour(e.getKey(), e.getValue()[0], e.getValue()[1])).toList();

        List<Message> messages = new ArrayList<>(jdbc.query("SELECT m.id, m.author_account_id, a.name, m.body,"
                + " m.posted_at, r.reporter_account_id FROM war_chat_messages m"
                + " LEFT JOIN accounts a ON a.id = m.author_account_id"
                + " LEFT JOIN war_chat_reports r ON r.message_id = m.id AND r.reporter_account_id = ?"
                + " WHERE m.war_id = ? AND m.removed_at IS NULL ORDER BY m.posted_at DESC, m.id LIMIT "
                + CHAT_HISTORY,
                (rs, i) -> new Message(rs.getString(1), new PoliticsView.Person(rs.getString(2), rs.getString(3)),
                        rs.getString(4), rs.getObject(5, OffsetDateTime.class), rs.getString(6) != null),
                viewerId, warId));
        Collections.reverse(messages);
        return new Room(warId, fighters, parties, hours,
                new Chat(open, open ? nextPostAt(warId, viewerId, now) : null, messages));
    }

    /**
     * Denuncia uma mensagem do chat da guerra (⚑). Cada jogador conta uma vez;
     * a própria mensagem não pode. As denunciadas vão para o painel do admin.
     */
    @Transactional
    public Room report(Player player, String worldId, String warId, String messageId) {
        requireActive(worldId, player.id());
        boolean open = requireWar(worldId, warId);
        List<String> authors = jdbc.query("SELECT author_account_id FROM war_chat_messages"
                + " WHERE id = ? AND war_id = ? AND removed_at IS NULL", (rs, i) -> rs.getString(1), messageId, warId);
        if (authors.isEmpty()) {
            throw new ResourceNotFoundException("Mensagem " + messageId + " não encontrada");
        }
        if (authors.get(0).equals(player.id())) {
            throw new InvalidCommandException("Comando inválido",
                    Map.of("messageId", "não dá para denunciar a própria mensagem"));
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        Integer already = jdbc.queryForObject("SELECT COUNT(*) FROM war_chat_reports"
                + " WHERE message_id = ? AND reporter_account_id = ?", Integer.class, messageId, player.id());
        if (already == null || already == 0) {
            jdbc.update("INSERT INTO war_chat_reports (message_id, reporter_account_id, reported_at) VALUES (?, ?, ?)",
                    messageId, player.id(), now);
        }
        return view(worldId, warId, open, player.id(), now);
    }

    /** Mensagens recentes dos chats de guerra do mundo, com o número de denúncias (painel do admin). */
    @Transactional(readOnly = true)
    public List<ModerationLine> moderation(String worldId, int limit) {
        return jdbc.query("SELECT m.id, m.war_id, m.author_account_id, a.name, m.body, m.posted_at,"
                + " (SELECT COUNT(*) FROM war_chat_reports r WHERE r.message_id = m.id)"
                + " FROM war_chat_messages m LEFT JOIN accounts a ON a.id = m.author_account_id"
                + " WHERE m.world_id = ? AND m.removed_at IS NULL ORDER BY m.posted_at DESC, m.id LIMIT " + limit,
                (rs, i) -> new ModerationLine(rs.getString(1), rs.getString(2), rs.getString(3),
                        rs.getString(4) == null ? rs.getString(3) : rs.getString(4), rs.getString(5),
                        rs.getObject(6, OffsetDateTime.class), rs.getInt(7)),
                worldId);
    }

    /** Apaga uma mensagem do chat de guerra (admin); falso se ela não é de um chat de guerra deste mundo. */
    @Transactional
    public boolean remove(String worldId, String messageId, String by) {
        List<String> found = jdbc.query("SELECT id FROM war_chat_messages WHERE id = ? AND world_id = ?",
                (rs, i) -> rs.getString(1), messageId, worldId);
        if (found.isEmpty()) {
            return false;
        }
        jdbc.update("UPDATE war_chat_messages SET removed_at = ?, removed_by = ? WHERE id = ? AND removed_at IS NULL",
                OffsetDateTime.now(clock), by, messageId);
        return true;
    }

    private OffsetDateTime nextPostAt(String warId, String accountId, OffsetDateTime now) {
        List<OffsetDateTime> last = jdbc.query("SELECT posted_at FROM war_chat_messages"
                + " WHERE war_id = ? AND author_account_id = ? ORDER BY posted_at DESC LIMIT 1",
                (rs, i) -> rs.getObject(1, OffsetDateTime.class), warId, accountId);
        return last.stream()
                .map(at -> at.plusSeconds(rules.politics().chatCooldownSeconds()))
                .filter(next -> next.isAfter(now))
                .findFirst().orElse(null);
    }

    /** A guerra existe neste mundo; devolve se está aberta. */
    private boolean requireWar(String worldId, String warId) {
        List<Boolean> open = jdbc.query("SELECT closed_at IS NULL FROM wars WHERE id = ? AND world_id = ?",
                (rs, i) -> rs.getBoolean(1), warId, worldId);
        if (open.isEmpty()) {
            throw new ResourceNotFoundException("Guerra " + warId + " não encontrada");
        }
        return open.get(0);
    }

    private void requireActive(String worldId, String accountId) {
        players.findById(new WorldPlayerKey(worldId, accountId))
                .filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
    }
}
