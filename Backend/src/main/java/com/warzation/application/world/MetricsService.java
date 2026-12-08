package com.warzation.application.world;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.warzation.application.ResourceNotFoundException;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldCountry;
import com.warzation.domain.world.WorldCountryRepository;
import com.warzation.domain.world.WorldRepository;
import com.warzation.domain.world.WorldStatus;
import java.sql.Date;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Métricas de linha de base do portão da A5 (Docs/06, seção 8, parte 2), as
 * da tabela de pontos fracos da análise que o clone já consegue medir. Dias
 * são datas UTC do relógio real, não dias do mundo.
 */
@Service
public class MetricsService {

    /** Quem entrou há até tantos dias conta como novato. */
    static final int NEWCOMER_DAYS = 30;

    private final JdbcTemplate jdbc;
    private final WorldRepository worlds;
    private final WorldCountryRepository countries;
    private final Happiness happiness;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public MetricsService(JdbcTemplate jdbc, WorldRepository worlds, WorldCountryRepository countries,
            Happiness happiness, ObjectMapper objectMapper, Clock clock) {
        this.jdbc = jdbc;
        this.worlds = worlds;
        this.countries = countries;
        this.happiness = happiness;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    /** Parte de um todo; {@code percent} é nulo quando o grupo está vazio. */
    public record Rate(int total, int count, Double percent) {
        static Rate of(int total, int count) {
            return new Rate(total, count, total == 0 ? null : Math.round(count * 1000.0 / total) / 10.0);
        }
    }

    public record Players(int joined, int inWorld, int activeToday, int activeLast7Days) {
    }

    /** Volta no dia N depois da entrada, entre quem entrou há pelo menos N dias. */
    public record Retention(Rate d1, Rate d7, Rate d30) {
    }

    /** Dano somado por jogador em todas as guerras: média do top 10% contra a mediana. */
    public record Damage(int fighters, long top10Average, long median, Double ratio) {
    }

    public record Wars(int closed, int conquestsClosed, int conquestsWithoutAttackers, int revoltsWon) {
    }

    /** Felicidade média (%) de todos os países e dos que estão em guerra agora. */
    public record Mood(Double allCountries, int countriesAtWar, Double atWar) {
    }

    public record Power(int countriesWithHead, int distinctParties) {
    }

    public record Metrics(String worldId, String worldName, OffsetDateTime takenAt, Players players,
            Retention retention, Rate newcomersWithOffice, Damage damage, long warXpTotal, Double warXpPerPlayer,
            Wars wars, Mood happiness, Power power) {
    }

    public record Snapshot(LocalDate takenOn, OffsetDateTime takenAt, JsonNode data) {
    }

    /** Marca que o jogador esteve no jogo hoje. Chamar com a linha do jogador já travada. */
    public void markActive(String worldId, String accountId, OffsetDateTime at) {
        jdbc.update("INSERT INTO player_active_days (world_id, account_id, active_on) SELECT ?, ?, ?"
                + " WHERE NOT EXISTS (SELECT 1 FROM player_active_days"
                + " WHERE world_id = ? AND account_id = ? AND active_on = ?)",
                worldId, accountId, dateOf(at), worldId, accountId, dateOf(at));
    }

    @Transactional(readOnly = true)
    public Metrics current(String worldId) {
        World world = worlds.findById(worldId)
                .orElseThrow(() -> new ResourceNotFoundException("Mundo não encontrado: " + worldId));
        OffsetDateTime now = OffsetDateTime.now(clock);
        LocalDate today = now.withOffsetSameInstant(ZoneOffset.UTC).toLocalDate();

        Map<String, LocalDate> joined = new HashMap<>();
        Set<String> inWorld = new HashSet<>();
        jdbc.query("SELECT account_id, joined_at, left_at FROM world_players WHERE world_id = ?", rs -> {
            String id = rs.getString(1);
            joined.put(id, rs.getObject(2, OffsetDateTime.class).withOffsetSameInstant(ZoneOffset.UTC)
                    .toLocalDate());
            if (rs.getObject(3) == null) {
                inWorld.add(id);
            }
        }, worldId);
        Map<String, Set<LocalDate>> activeDays = new HashMap<>();
        jdbc.query("SELECT account_id, active_on FROM player_active_days WHERE world_id = ?",
                rs -> {
                    activeDays.computeIfAbsent(rs.getString(1), k -> new HashSet<>())
                            .add(rs.getDate(2).toLocalDate());
                }, worldId);

        int activeToday = 0;
        int active7 = 0;
        for (Set<LocalDate> days : activeDays.values()) {
            if (days.contains(today)) {
                activeToday++;
            }
            if (days.stream().anyMatch(d -> !d.isBefore(today.minusDays(6)))) {
                active7++;
            }
        }
        Players players = new Players(joined.size(), inWorld.size(), activeToday, active7);
        Retention retention = new Retention(retention(joined, activeDays, today, 1),
                retention(joined, activeDays, today, 7), retention(joined, activeDays, today, 30));

        Set<String> officeHolders = officeHolders(worldId);
        List<String> newcomers = inWorld.stream()
                .filter(id -> !joined.get(id).isBefore(today.minusDays(NEWCOMER_DAYS)))
                .toList();
        Rate newcomersWithOffice = Rate.of(newcomers.size(),
                (int) newcomers.stream().filter(officeHolders::contains).count());

        long warXp = jdbc.queryForObject(
                "SELECT COALESCE(SUM(amount), 0) FROM xp_gains WHERE world_id = ? AND source = 'GUERRA'",
                Long.class, worldId);
        Double warXpPerPlayer = inWorld.isEmpty() ? null : Math.round(warXp * 10.0 / inWorld.size()) / 10.0;

        return new Metrics(worldId, world.getName(), now, players, retention, newcomersWithOffice,
                damage(worldId), warXp, warXpPerPlayer, wars(worldId), mood(worldId), power(worldId));
    }

    /** Guarda a foto de hoje (a mais nova do dia fica). */
    @Transactional
    public Snapshot save(String worldId) {
        Metrics metrics = current(worldId);
        LocalDate day = metrics.takenAt().withOffsetSameInstant(ZoneOffset.UTC).toLocalDate();
        String json;
        try {
            json = objectMapper.writeValueAsString(metrics);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Métricas sem JSON", exception);
        }
        jdbc.update("DELETE FROM metric_snapshots WHERE world_id = ? AND taken_on = ?", worldId, Date.valueOf(day));
        jdbc.update("INSERT INTO metric_snapshots (world_id, taken_on, taken_at, data) VALUES (?, ?, ?, ?)",
                worldId, Date.valueOf(day), metrics.takenAt(), json);
        return new Snapshot(day, metrics.takenAt(), objectMapper.valueToTree(metrics));
    }

    /** Uma foto por dia de cada mundo aberto: a primeira do dia vem do tique do relógio. */
    @Transactional
    public int saveDue() {
        LocalDate today = dateOf(OffsetDateTime.now(clock)).toLocalDate();
        int saved = 0;
        for (World world : worlds.findAllByOrderByCreatedAtDesc()) {
            if (world.getStatus() != WorldStatus.OPEN && world.getStatus() != WorldStatus.RUNNING) {
                continue;
            }
            Integer found = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM metric_snapshots WHERE world_id = ? AND taken_on = ?", Integer.class,
                    world.getId(), Date.valueOf(today));
            if (found == null || found == 0) {
                save(world.getId());
                saved++;
            }
        }
        return saved;
    }

    @Transactional(readOnly = true)
    public List<Snapshot> history(String worldId) {
        if (!worlds.existsById(worldId)) {
            throw new ResourceNotFoundException("Mundo não encontrado: " + worldId);
        }
        return jdbc.query("SELECT taken_on, taken_at, data FROM metric_snapshots WHERE world_id = ? ORDER BY taken_on",
                (rs, n) -> new Snapshot(rs.getDate(1).toLocalDate(), rs.getObject(2, OffsetDateTime.class),
                        readJson(rs.getString(3))),
                worldId);
    }

    private static Rate retention(Map<String, LocalDate> joined, Map<String, Set<LocalDate>> activeDays,
            LocalDate today, int n) {
        int cohort = 0;
        int back = 0;
        for (Map.Entry<String, LocalDate> entry : joined.entrySet()) {
            LocalDate target = entry.getValue().plusDays(n);
            if (target.isAfter(today)) {
                continue;
            }
            cohort++;
            if (activeDays.getOrDefault(entry.getKey(), Set.of()).contains(target)) {
                back++;
            }
        }
        return Rate.of(cohort, back);
    }

    /** Chefe de Estado, primeiro-ministro, ministro, governador ou deputado. */
    private Set<String> officeHolders(String worldId) {
        Set<String> holders = new HashSet<>();
        holders.addAll(jdbc.queryForList("SELECT head_account_id FROM world_countries WHERE world_id = ?"
                + " AND head_account_id IS NOT NULL", String.class, worldId));
        holders.addAll(jdbc.queryForList("SELECT prime_minister_account_id FROM world_countries WHERE world_id = ?"
                + " AND prime_minister_account_id IS NOT NULL", String.class, worldId));
        holders.addAll(jdbc.queryForList("SELECT account_id FROM cabinet_members WHERE world_id = ?",
                String.class, worldId));
        holders.addAll(jdbc.queryForList("SELECT account_id FROM province_governors WHERE world_id = ?",
                String.class, worldId));
        holders.addAll(jdbc.queryForList("SELECT account_id FROM parliament_seats WHERE world_id = ?"
                + " AND account_id IS NOT NULL", String.class, worldId));
        return holders;
    }

    private Damage damage(String worldId) {
        List<Long> totals = new ArrayList<>(jdbc.queryForList("SELECT SUM(p.damage) FROM war_participants p"
                + " JOIN wars w ON w.id = p.war_id WHERE w.world_id = ? GROUP BY p.account_id", Long.class, worldId));
        totals.removeIf(total -> total == null || total <= 0);
        if (totals.isEmpty()) {
            return new Damage(0, 0, 0, null);
        }
        Collections.sort(totals);
        int size = totals.size();
        long median = size % 2 == 1 ? totals.get(size / 2) : (totals.get(size / 2 - 1) + totals.get(size / 2)) / 2;
        int top = Math.max(1, (int) Math.ceil(size / 10.0));
        long topAverage = Math.round(totals.subList(size - top, size).stream().mapToLong(Long::longValue).average()
                .orElse(0));
        Double ratio = median == 0 ? null : Math.round(topAverage * 100.0 / median) / 100.0;
        return new Damage(size, topAverage, median, ratio);
    }

    private Wars wars(String worldId) {
        return jdbc.queryForObject("SELECT"
                + " COUNT(CASE WHEN closed_at IS NOT NULL THEN 1 END),"
                + " COUNT(CASE WHEN closed_at IS NOT NULL AND kind = 'CONQUISTA' THEN 1 END),"
                + " COUNT(CASE WHEN closed_at IS NOT NULL AND kind = 'CONQUISTA' AND attack_damage = 0 THEN 1 END),"
                + " COUNT(CASE WHEN kind = 'REVOLTA' AND result = 'ATAQUE' THEN 1 END)"
                + " FROM wars WHERE world_id = ?",
                (rs, n) -> new Wars(rs.getInt(1), rs.getInt(2), rs.getInt(3), rs.getInt(4)), worldId);
    }

    private Mood mood(String worldId) {
        Set<String> atWar = new HashSet<>();
        jdbc.query("SELECT attacker_country_id, defender_country_id FROM wars WHERE world_id = ?"
                + " AND closed_at IS NULL AND kind <> 'EVENTO'", rs -> {
                    atWar.add(rs.getString(1));
                    atWar.add(rs.getString(2));
                }, worldId);
        List<WorldCountry> living = countries.findByWorldId(worldId).stream()
                .filter(c -> !c.isExtinct() && !c.isAwaitingFounding())
                .toList();
        List<WorldCountry> fighting = living.stream().filter(c -> atWar.contains(c.getId())).toList();
        return new Mood(average(living), fighting.size(), average(fighting));
    }

    private Double average(List<WorldCountry> list) {
        if (list.isEmpty()) {
            return null;
        }
        return Math.round(list.stream().mapToInt(happiness::of).average().orElse(0) * 10) / 10.0;
    }

    private Power power(String worldId) {
        return jdbc.queryForObject("SELECT COUNT(c.head_account_id), COUNT(DISTINCT p.party_id)"
                + " FROM world_countries c LEFT JOIN world_players p"
                + " ON p.world_id = c.world_id AND p.account_id = c.head_account_id"
                + " WHERE c.world_id = ? AND c.extinct_at IS NULL",
                (rs, n) -> new Power(rs.getInt(1), rs.getInt(2)), worldId);
    }

    private static Date dateOf(OffsetDateTime at) {
        return Date.valueOf(at.withOffsetSameInstant(ZoneOffset.UTC).toLocalDate());
    }

    private JsonNode readJson(String json) {
        try {
            return objectMapper.readTree(json);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Foto de métricas com JSON inválido", exception);
        }
    }
}
