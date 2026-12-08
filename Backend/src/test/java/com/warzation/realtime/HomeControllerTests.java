package com.warzation.realtime;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.warzation.application.clock.ClockTestSupport;
import com.warzation.application.clock.ClockTestSupport.MutableClock;
import com.warzation.application.player.Player;
import com.warzation.application.world.WorldEventLog;
import com.warzation.application.world.WorldService;
import com.warzation.domain.world.WorldEvent;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

/** Início (Docs/06, T1): posição no país, situação mundial e notícias mundiais. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:home;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class HomeControllerTests {

    private static final Player P1 = new Player("jogador-1", "Jogador 1");
    private static final Player P2 = new Player("jogador-2", "Jogador 2");
    private static final Player P3 = new Player("jogador-3", "Jogador 3");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private WorldService worldService;

    @Autowired
    private WorldEventLog eventLog;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private MutableClock clock;

    @Autowired
    private TransactionTemplate transactions;

    private String worldId;

    @BeforeEach
    void world() {
        clock.set(ClockTestSupport.T0);
        for (Player player : List.of(P1, P2, P3)) {
            String previous = worldService.account(player).activeWorldId();
            if (previous != null) {
                worldService.leave(player, UUID.randomUUID(), previous);
            }
        }
        worldId = worldService.create(P1, UUID.randomUUID(), "nordeste-teste", "Mundo do início").world().id();
        worldService.join(P1, UUID.randomUUID(), worldId, "PI");
        worldService.join(P2, UUID.randomUUID(), worldId, "CE");
        worldService.join(P3, UUID.randomUUID(), worldId, "CE");
    }

    @Test
    void showsTheRankInTheCountryTheWorldNumbersAndTheNews() throws Exception {
        // Jogador 3 tem mais XP que o 2: o 2 fica em segundo entre os 2 cidadãos do Ceará.
        jdbc.update("UPDATE world_players SET xp = 50 WHERE world_id = ? AND account_id = 'jogador-3'", worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        String warId = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO wars (id, world_id, kind, attacker_country_id, defender_country_id,"
                + " attacker_province_id, target_province_id, declared_at, starts_at, ends_at, closed_at, result)"
                + " VALUES (?, ?, 'CONQUISTA', 'PI', 'CE', 'pi-teresina', 'ce-fortaleza', ?, ?, ?, ?, 'ATAQUE')",
                warId, worldId, now, now, now.plusDays(1), now);
        String operation = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO wars (id, world_id, kind, attacker_country_id, defender_country_id,"
                + " attacker_province_id, target_province_id, declared_at, starts_at, ends_at)"
                + " VALUES (?, ?, 'OPERACAO', 'PI', 'PI', 'pi-teresina', 'pi-teresina', ?, ?, ?)",
                operation, worldId, now, now, now.plusDays(1));
        transactions.executeWithoutResult(status -> {
            eventLog.record(worldId, WorldEvent.WAR_DECLARED, null, null, now, data("warId", warId,
                    "attacker", "PI", "defender", "CE", "from", "pi-teresina", "target", "ce-fortaleza"));
            eventLog.record(worldId, WorldEvent.WAR_ENDED, null, null, now, data(
                    "warId", warId, "result", "ATAQUE", "attackDamage", 10, "defenseDamage", 0));
            // Operação militar não vira notícia.
            eventLog.record(worldId, WorldEvent.WAR_ENDED, null, null, now, data(
                    "warId", operation, "result", "DEFESA", "attackDamage", 0, "defenseDamage", 0));
            eventLog.record(worldId, WorldEvent.ELECTION_CLOSED, null, null, now, data(
                    "countryId", "CE", "electionId", "e1", "president", "jogador-2", "seats", Map.of()));
        });

        mockMvc.perform(get("/api/v1/worlds/{id}/home", worldId)
                        .header("Authorization", "Bearer token-de-teste-jogador-2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rank.countryId", equalTo("CE")))
                .andExpect(jsonPath("$.rank.position", equalTo(2)))
                .andExpect(jsonPath("$.rank.of", equalTo(2)))
                .andExpect(jsonPath("$.stats.wars", equalTo(1)))
                .andExpect(jsonPath("$.stats.players", equalTo(3)))
                .andExpect(jsonPath("$.stats.parties", equalTo(0)))
                .andExpect(jsonPath("$.news", hasSize(3)))
                .andExpect(jsonPath("$.news[0].kind", equalTo("ELEICAO")))
                .andExpect(jsonPath("$.news[0].text", equalTo("Jogador 2 venceu a eleição presidencial de Ceará.")))
                .andExpect(jsonPath("$.news[1].kind", equalTo("FIM_DE_GUERRA")))
                .andExpect(jsonPath("$.news[1].text", startsWith("Piauí conquistou ")))
                .andExpect(jsonPath("$.news[2].text", startsWith("Piauí declarou guerra a Ceará por ")));

        mockMvc.perform(get("/api/v1/worlds/{id}/news?limit=1", worldId)
                        .header("Authorization", "Bearer token-de-teste-jogador-2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    private static Map<String, Object> data(Object... pairs) {
        Map<String, Object> data = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            data.put((String) pairs[i], pairs[i + 1]);
        }
        return data;
    }
}
