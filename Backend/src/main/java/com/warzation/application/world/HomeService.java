package com.warzation.application.world;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.warzation.application.player.Player;
import com.warzation.application.rules.GameRules;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldEventRepository;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dados do Início (Docs/06, T1): posição do jogador entre os cidadãos do país,
 * números do mundo (situação mundial) e as últimas notícias mundiais, montadas
 * a partir do registro de eventos.
 */
@Service
public class HomeService {

    /** Quantas notícias o Início mostra; "mais notícias" pede o dobro. */
    static final int NEWS = 10;
    static final int MAX_NEWS = 50;

    /** Eventos que viram notícia mundial. */
    static final List<String> NEWS_TYPES = List.of(
            WorldEvent.WAR_DECLARED,
            WorldEvent.WAR_ENDED,
            WorldEvent.EVENT_WAR_OPENED,
            WorldEvent.PROVINCE_INDEPENDENT,
            WorldEvent.COUNTRY_FOUNDED,
            WorldEvent.PROVINCE_TRANSFERRED,
            WorldEvent.ELECTION_CLOSED,
            WorldEvent.GOVERNMENT_FORM_CHANGED,
            WorldEvent.MONARCH_CROWNED,
            WorldEvent.PARTY_FOUNDED);

    private static final Map<String, String> FORMS = Map.of(
            "REPUBLICA", "república",
            "REPUBLICA_PARLAMENTARISTA", "república parlamentarista",
            "MONARQUIA_CONSTITUCIONAL", "monarquia constitucional",
            "DITADURA", "ditadura");

    private final JdbcTemplate jdbc;
    private final WorldPlayerRepository players;
    private final WorldEventRepository events;
    private final ProvinceTransfers transfers;
    private final GameRules rules;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public HomeService(JdbcTemplate jdbc, WorldPlayerRepository players, WorldEventRepository events,
            ProvinceTransfers transfers, GameRules rules, ObjectMapper objectMapper, Clock clock) {
        this.jdbc = jdbc;
        this.players = players;
        this.events = events;
        this.transfers = transfers;
        this.rules = rules;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    /** Posição pelo XP total entre os cidadãos ativos do país (1 = mais XP). */
    public record CountryRank(String countryId, String countryName, long position, long of) {
    }

    /** Situação mundial: guerras abertas, províncias, países com território, partidos, jogadores, fábricas e ativos hoje. */
    public record Stats(long wars, long provinces, long countries, long parties, long players, long factories,
            long activeToday) {
    }

    /**
     * Notícia mundial. {@code kind} é o selo: GUERRA, FIM_DE_GUERRA, INDEPENDENCIA,
     * TERRITORIO, ELEICAO, GOVERNO ou PARTIDO.
     */
    public record News(long seq, String kind, OffsetDateTime at, String text) {
    }

    public record Home(CountryRank rank, Stats stats, List<News> news) {
    }

    @Transactional(readOnly = true)
    public Home home(Player player, String worldId) {
        WorldPlayer me = players.findById(new WorldPlayerKey(worldId, player.id()))
                .filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
        return new Home(rank(worldId, me), stats(worldId), news(worldId, NEWS));
    }

    /** Mais notícias (até {@link #MAX_NEWS}). */
    @Transactional(readOnly = true)
    public List<News> news(Player player, String worldId, int limit) {
        players.findById(new WorldPlayerKey(worldId, player.id()))
                .filter(WorldPlayer::isActive)
                .orElseThrow(PlayerService::notInWorld);
        return news(worldId, Math.max(1, Math.min(limit, MAX_NEWS)));
    }

    private CountryRank rank(String worldId, WorldPlayer me) {
        String country = me.getCitizenshipCountryId();
        long mine = totalXp(me);
        List<WorldPlayer> citizens = players.findActive(worldId).stream()
                .filter(p -> country.equals(p.getCitizenshipCountryId()))
                .toList();
        long ahead = citizens.stream()
                .filter(p -> !p.getAccountId().equals(me.getAccountId()))
                .filter(p -> totalXp(p) > mine)
                .count();
        return new CountryRank(country, countryNames(worldId).getOrDefault(country, country), ahead + 1,
                citizens.size());
    }

    private long totalXp(WorldPlayer player) {
        return rules.progression().totalTo(player.getLevel()) + player.getXp();
    }

    private Stats stats(String worldId) {
        LocalDate today = OffsetDateTime.now(clock).withOffsetSameInstant(ZoneOffset.UTC).toLocalDate();
        return new Stats(
                count("SELECT COUNT(*) FROM wars WHERE world_id = ? AND closed_at IS NULL", worldId),
                count("SELECT COUNT(*) FROM world_provinces WHERE world_id = ?", worldId),
                count("SELECT COUNT(DISTINCT country_id) FROM world_provinces WHERE world_id = ?", worldId),
                count("SELECT COUNT(*) FROM parties WHERE world_id = ? AND dissolved_at IS NULL", worldId),
                count("SELECT COUNT(*) FROM world_players WHERE world_id = ? AND left_at IS NULL", worldId),
                count("SELECT COUNT(*) FROM factories WHERE world_id = ? AND owner_account_id IS NOT NULL", worldId),
                count("SELECT COUNT(*) FROM player_active_days WHERE world_id = ? AND active_on = ?", worldId,
                        java.sql.Date.valueOf(today)));
    }

    private long count(String sql, Object... args) {
        Long value = jdbc.queryForObject(sql, Long.class, args);
        return value == null ? 0 : value;
    }

    private List<News> news(String worldId, int limit) {
        List<WorldEvent> found = events.findByWorldIdAndEventTypeInOrderBySeqDesc(worldId, NEWS_TYPES,
                PageRequest.of(0, limit));
        Names names = new Names(worldId);
        List<News> news = new ArrayList<>();
        for (WorldEvent event : found) {
            JsonNode data = read(event.getData());
            text(event.getEventType(), data, names)
                    .ifPresent(item -> news.add(new News(event.getSeq(), item[0], event.getOccurredAt(), item[1])));
        }
        return news;
    }

    /** Selo e texto da notícia; vazio quando o evento não vira notícia (operação militar, por exemplo). */
    private Optional<String[]> text(String type, JsonNode data, Names names) {
        return switch (type) {
            case WorldEvent.WAR_DECLARED -> Optional.of(new String[] {"GUERRA",
                    names.country(data, "attacker") + " declarou guerra a " + names.country(data, "defender")
                            + " por " + names.province(data, "target") + "."});
            case WorldEvent.WAR_ENDED -> warEnded(data, names);
            case WorldEvent.EVENT_WAR_OPENED -> Optional.of(new String[] {"GUERRA",
                    "Começou a guerra de evento " + data.path("name").asText() + ": "
                            + data.path("attackLabel").asText() + " × " + data.path("defenseLabel").asText() + "."});
            case WorldEvent.PROVINCE_INDEPENDENT -> Optional.of(new String[] {"INDEPENDENCIA",
                    names.province(data, "provinceId") + " se declarou independente de "
                            + names.country(data, "from") + "."});
            case WorldEvent.COUNTRY_FOUNDED -> Optional.of(new String[] {"INDEPENDENCIA",
                    "Fundado o país " + names.country(data, "countryId") + "."});
            case WorldEvent.PROVINCE_TRANSFERRED -> Optional.of(new String[] {"TERRITORIO",
                    names.country(data, "from") + " entregou " + names.province(data, "provinceId") + " a "
                            + names.country(data, "to") + "."});
            case WorldEvent.ELECTION_CLOSED -> Optional.of(new String[] {"ELEICAO",
                    data.hasNonNull("president")
                            ? names.player(data.path("president").asText()) + " venceu a eleição presidencial de "
                                    + names.country(data, "countryId") + "."
                            : "Eleição encerrada em " + names.country(data, "countryId") + ", sem presidente eleito."});
            case WorldEvent.GOVERNMENT_FORM_CHANGED -> Optional.of(new String[] {"GOVERNO",
                    names.country(data, "countryId") + " virou "
                            + FORMS.getOrDefault(data.path("to").asText(), data.path("to").asText()) + "."});
            case WorldEvent.MONARCH_CROWNED -> Optional.of(new String[] {"GOVERNO",
                    names.player(data.path("accountId").asText()) + " assumiu o trono de "
                            + names.country(data, "countryId") + "."});
            case WorldEvent.PARTY_FOUNDED -> Optional.of(new String[] {"PARTIDO",
                    "Fundado o partido " + data.path("name").asText() + "."});
            default -> Optional.empty();
        };
    }

    private Optional<String[]> warEnded(JsonNode data, Names names) {
        String warId = data.path("warId").asText();
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT w.kind, w.attacker_country_id, w.defender_country_id, w.target_province_id, e.name "
                        + "FROM wars w LEFT JOIN war_events e ON e.war_id = w.id WHERE w.id = ?", warId);
        if (rows.isEmpty()) {
            return Optional.empty();
        }
        Map<String, Object> war = rows.get(0);
        String kind = String.valueOf(war.get("kind"));
        String result = data.path("result").asText();
        if ("OPERACAO".equals(kind)) {
            return Optional.empty();
        }
        if ("EVENTO".equals(kind)) {
            return Optional.of(new String[] {"FIM_DE_GUERRA", "Terminou a guerra de evento " + war.get("name") + "."});
        }
        String attacker = names.country(String.valueOf(war.get("attacker_country_id")));
        String defender = names.country(String.valueOf(war.get("defender_country_id")));
        String target = names.province(String.valueOf(war.get("target_province_id")));
        String text = switch (result) {
            case "ATAQUE" -> switch (kind) {
                case "REVOLTA" -> "A revolta venceu em " + defender + ".";
                case "INDEPENDENCIA" -> target + " venceu a guerra de independência contra " + defender + ".";
                default -> attacker + " conquistou " + target + " de " + defender + ".";
            };
            case "DEFESA" -> defender + " defendeu " + target + " do ataque de " + attacker + ".";
            case "CESSAR_FOGO" -> "Cessar-fogo entre " + attacker + " e " + defender + " em " + target + ".";
            default -> "Terminou sem vencedor a guerra entre " + attacker + " e " + defender + " por " + target + ".";
        };
        return Optional.of(new String[] {"FIM_DE_GUERRA", text});
    }

    private JsonNode read(String json) {
        try {
            return objectMapper.readTree(json == null ? "{}" : json);
        } catch (JsonProcessingException exception) {
            return objectMapper.createObjectNode();
        }
    }

    private Map<String, String> countryNames(String worldId) {
        Map<String, String> names = new HashMap<>();
        jdbc.query("SELECT id, name FROM world_countries WHERE world_id = ?",
                rs -> {
                    names.put(rs.getString(1), rs.getString(2));
                }, worldId);
        return names;
    }

    /** Nomes resolvidos uma vez por pedido. */
    private final class Names {
        private final String worldId;
        private final Map<String, String> countries;
        private final Map<String, String> playerNames = new HashMap<>();

        Names(String worldId) {
            this.worldId = worldId;
            this.countries = countryNames(worldId);
        }

        String country(JsonNode data, String field) {
            return country(data.path(field).asText());
        }

        String country(String id) {
            return countries.getOrDefault(id, id);
        }

        String province(JsonNode data, String field) {
            return province(data.path(field).asText());
        }

        String province(String id) {
            return transfers.provinceNameOf(worldId, id);
        }

        String player(String accountId) {
            return playerNames.computeIfAbsent(accountId, id -> jdbc
                    .queryForList("SELECT name FROM accounts WHERE id = ?", String.class, id).stream()
                    .findFirst().orElse(id));
        }
    }
}
