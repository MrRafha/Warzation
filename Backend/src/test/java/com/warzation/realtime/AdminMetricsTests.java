package com.warzation.realtime;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.warzation.application.clock.ClockTestSupport;
import com.warzation.application.clock.ClockTestSupport.MutableClock;
import com.warzation.application.player.Player;
import com.warzation.application.world.MetricsService;
import com.warzation.application.world.WorldService;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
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

/**
 * Métricas do painel do admin (Docs/06, seção 8, parte 2): retenção pelos
 * dias em que cada jogador abriu o jogo, cargos de novatos, dano, guerras,
 * felicidade, partidos no poder e a foto diária.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:adminmetrics;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class AdminMetricsTests {

    private static final String ADMIN = "token-de-teste-admin";
    private static final Player P1 = new Player("jogador-1", "Jogador 1");
    private static final Player P2 = new Player("jogador-2", "Jogador 2");
    private static final Player P3 = new Player("jogador-3", "Jogador 3");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private WorldService worldService;

    @Autowired
    private MetricsService metrics;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private MutableClock clock;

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
        worldId = worldService.create(P1, UUID.randomUUID(), "nordeste-teste", "Mundo das métricas").world().id();
        worldService.join(P1, UUID.randomUUID(), worldId, "PI");
        worldService.join(P2, UUID.randomUUID(), worldId, "CE");
        worldService.join(P3, UUID.randomUUID(), worldId, "CE");
    }

    @Test
    void measuresTheBaselineAndKeepsOneSnapshotPerDay() throws Exception {
        // Dia 1: só o jogador 1 volta. Dia 7: voltam o 1 e o 2.
        clock.advance(Duration.ofDays(1));
        me("token-de-teste-jogador-1");
        clock.advance(Duration.ofDays(6));
        me("token-de-teste-jogador-1");
        me("token-de-teste-jogador-2");
        me("token-de-teste-jogador-2"); // a segunda visita do dia não conta de novo

        // Jogador 1 chefe de Estado do PI; uma guerra aberta PI × CE, uma conquista sem dano de ataque
        // e uma revolta vencida.
        jdbc.update("UPDATE world_countries SET head_account_id = 'jogador-1' WHERE world_id = ? AND id = 'PI'",
                worldId);
        OffsetDateTime now = OffsetDateTime.now(clock);
        String open = UUID.randomUUID().toString();
        war(open, "CONQUISTA", null, null, 1110, now);
        war(UUID.randomUUID().toString(), "CONQUISTA", now, "DEFESA", 0, now);
        war(UUID.randomUUID().toString(), "REVOLTA", now, "ATAQUE", 0, now);
        jdbc.update("INSERT INTO war_participants (war_id, account_id, side, damage, hits) VALUES"
                + " (?, 'jogador-1', 'ATAQUE', 1000, 1), (?, 'jogador-2', 'DEFESA', 100, 1),"
                + " (?, 'jogador-3', 'DEFESA', 10, 1)",
                open, open, open);

        mockMvc.perform(get("/api/v1/admin/worlds/{id}/metrics", worldId).header("X-Admin-Token", "errado"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/admin/worlds/{id}/metrics", worldId).header("X-Admin-Token", ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.players.joined", equalTo(3)))
                .andExpect(jsonPath("$.players.inWorld", equalTo(3)))
                .andExpect(jsonPath("$.players.activeToday", equalTo(2)))
                .andExpect(jsonPath("$.players.activeLast7Days", equalTo(2)))
                .andExpect(jsonPath("$.retention.d1.total", equalTo(3)))
                .andExpect(jsonPath("$.retention.d1.count", equalTo(1)))
                .andExpect(jsonPath("$.retention.d1.percent", equalTo(33.3)))
                .andExpect(jsonPath("$.retention.d7.count", equalTo(2)))
                .andExpect(jsonPath("$.retention.d7.percent", equalTo(66.7)))
                .andExpect(jsonPath("$.retention.d30.total", equalTo(0)))
                .andExpect(jsonPath("$.retention.d30.percent").value(nullValue()))
                .andExpect(jsonPath("$.newcomersWithOffice.total", equalTo(3)))
                .andExpect(jsonPath("$.newcomersWithOffice.count", equalTo(1)))
                .andExpect(jsonPath("$.damage.fighters", equalTo(3)))
                .andExpect(jsonPath("$.damage.median", equalTo(100)))
                .andExpect(jsonPath("$.damage.top10Average", equalTo(1000)))
                .andExpect(jsonPath("$.damage.ratio", equalTo(10.0)))
                .andExpect(jsonPath("$.wars.closed", equalTo(2)))
                .andExpect(jsonPath("$.wars.conquestsClosed", equalTo(1)))
                .andExpect(jsonPath("$.wars.conquestsWithoutAttackers", equalTo(1)))
                .andExpect(jsonPath("$.wars.revoltsWon", equalTo(1)))
                .andExpect(jsonPath("$.happiness.countriesAtWar", equalTo(2)))
                .andExpect(jsonPath("$.power.countriesWithHead", equalTo(1)))
                .andExpect(jsonPath("$.power.distinctParties", equalTo(0)));

        // A foto do dia: o tique guarda uma vez; guardar à mão substitui a do mesmo dia.
        org.junit.jupiter.api.Assertions.assertTrue(metrics.saveDue() >= 1);
        org.junit.jupiter.api.Assertions.assertEquals(0, metrics.saveDue());
        mockMvc.perform(post("/api/v1/admin/worlds/{id}/metrics/snapshot", worldId).header("X-Admin-Token", ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.players.activeToday", equalTo(2)));
        clock.advance(Duration.ofDays(1));
        metrics.saveDue();
        String today = OffsetDateTime.now(clock).withOffsetSameInstant(ZoneOffset.UTC).toLocalDate().toString();
        mockMvc.perform(get("/api/v1/admin/worlds/{id}/metrics/history", worldId).header("X-Admin-Token", ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[1].takenOn", equalTo(today)))
                .andExpect(jsonPath("$[1].data.players.activeToday", equalTo(0)));
    }

    private void me(String token) throws Exception {
        mockMvc.perform(get("/api/v1/worlds/{id}/me", worldId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    private void war(String id, String kind, OffsetDateTime closedAt, String result, long attackDamage,
            OffsetDateTime now) {
        jdbc.update("INSERT INTO wars (id, world_id, kind, attacker_country_id, defender_country_id,"
                + " attacker_province_id, target_province_id, declared_at, starts_at, ends_at, attack_damage,"
                + " closed_at, result) VALUES (?, ?, ?, 'PI', 'CE', 'pi-teresina', 'ce-fortaleza', ?, ?, ?, ?, ?, ?)",
                id, worldId, kind, now, now, now.plusDays(30), attackDamage, closedAt, result);
    }
}
