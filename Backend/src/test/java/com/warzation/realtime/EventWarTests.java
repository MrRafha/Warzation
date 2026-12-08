package com.warzation.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.lessThan;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.warzation.application.clock.ClockTestSupport;
import com.warzation.application.clock.ClockTestSupport.MutableClock;
import com.warzation.application.player.Player;
import com.warzation.application.world.WorldService;
import com.warzation.domain.politics.ProvinceGovernor;
import com.warzation.domain.politics.ProvinceGovernorRepository;
import com.warzation.domain.world.WorldCountryRepository;
import com.warzation.domain.world.WorldKey;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import com.warzation.domain.world.WorldProvinceRepository;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Guerra de evento (Docs/01, seção 9.4, parte 5e da Etapa A5): o admin abre,
 * cada jogador escolhe um lado e não troca, luta de qualquer lugar, o XP vem
 * multiplicado e o prêmio vai ao lado vencedor pela porcentagem do dano.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:eventwar;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class EventWarTests {

    private static final Player P1 = new Player("jogador-1", "Jogador 1");
    private static final Player P2 = new Player("jogador-2", "Jogador 2");
    private static final Player P3 = new Player("jogador-3", "Jogador 3");
    private static final Map<String, String> TOKENS = Map.of(
            "jogador-1", "Bearer token-de-teste-jogador-1",
            "jogador-2", "Bearer token-de-teste-jogador-2",
            "jogador-3", "Bearer token-de-teste-jogador-3");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private WorldService worldService;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private MutableClock clock;

    private String worldId;

    /** Três jogadores sem bônus: dano = poder bruto. */
    @BeforeEach
    void world() {
        clock.set(ClockTestSupport.T0);
        for (Player player : List.of(P1, P2, P3)) {
            String previous = worldService.account(player).activeWorldId();
            if (previous != null) {
                worldService.leave(player, UUID.randomUUID(), previous);
            }
        }
        worldId = worldService.create(P1, UUID.randomUUID(), "nordeste-teste", "Mundo do evento").world().id();
        worldService.join(P1, UUID.randomUUID(), worldId, "PI");
        worldService.join(P2, UUID.randomUUID(), worldId, "CE");
        worldService.join(P3, UUID.randomUUID(), worldId, "CE");
        jdbc.update("update world_players set level = 1, skill_quartel = 0, skill_tecnicas = 0, hp = 100,"
                + " money = 0 where world_id = ?", worldId);
    }

    @Test
    void sidesCompeteAndTheWinnersSplitThePrizeByDamage() throws Exception {
        admin("token-errado", Map.of("name", "X", "attackLabel", "A", "defenseLabel", "B"))
                .andExpect(status().isUnauthorized());
        admin("token-de-teste-admin", Map.of("name", "Festa", "attackLabel", "Azul", "defenseLabel", "azul"))
                .andExpect(status().isBadRequest());
        String body = admin("token-de-teste-admin", Map.of("name", "Guerra das Cores", "attackLabel", "Azul",
                "defenseLabel", "Vermelho", "hours", 24, "prizeMoney", 1000))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.xpMultiplier", equalTo(3)))
                .andReturn().getResponse().getContentAsString();
        String warId = objectMapper.readTree(body).get("warId").asText();

        wars(P1).andExpect(jsonPath("$.events", hasSize(1)))
                .andExpect(jsonPath("$.events[0].name", equalTo("Guerra das Cores")))
                .andExpect(jsonPath("$.active", hasSize(0)));

        // De qualquer lugar; XP triplicado (o golpe dá 3x o XP da regra de sempre).
        long damage = objectMapper.readTree(attack(P1, warId, "ATAQUE").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()).at("/hit/damage").asLong();
        String hit = attack(P2, warId, "DEFESA").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long xp = objectMapper.readTree(hit).at("/hit/xp").asLong();
        assertThat(xp % 3).isZero();
        attack(P3, warId, "DEFESA").andExpect(status().isCreated());

        // Lado fixo e sem automático.
        clock.advance(Duration.ofHours(1));
        attack(P1, warId, "DEFESA").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("WAR_SIDE_LOCKED")));
        command(P1, "/wars/" + warId + "/auto", Map.of("side", "ATAQUE", "mode", "NORMAL"))
                .andExpect(status().isBadRequest());

        // Fim: a defesa (dois golpes) vence; 1000 repartidos pelo dano de cada um.
        clock.advance(Duration.ofHours(24));
        wars(P1).andExpect(jsonPath("$.events[0].result", equalTo("DEFESA")))
                .andExpect(jsonPath("$.events[0].defenseDamage", equalTo((int) (2 * damage))));
        assertThat(money(P2) + money(P3)).isEqualTo(1000);
        assertThat(money(P2)).isEqualTo(500);
        assertThat(money(P1)).isZero();

        // Não conta como vitória no perfil.
        mockMvc.perform(get("/api/v1/worlds/{w}/players/{a}", worldId, P2.id())
                .header("Authorization", TOKENS.get(P1.id())))
                .andExpect(jsonPath("$.war.wins", equalTo(0)))
                .andExpect(jsonPath("$.war.wars", equalTo(0)));
    }

    private long money(Player player) {
        return jdbc.queryForObject("select money from world_players where world_id = ? and account_id = ?",
                Long.class, worldId, player.id());
    }

    private ResultActions admin(String token, Map<String, Object> body) throws Exception {
        return mockMvc.perform(post("/api/v1/admin/worlds/" + worldId + "/event-wars")
                .header("X-Admin-Token", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private ResultActions attack(Player player, String warId, String side) throws Exception {
        return command(player, "/wars/" + warId + "/attack", Map.of("side", side));
    }

    private ResultActions wars(Player viewer) throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/{w}/wars", worldId)
                .header("Authorization", TOKENS.get(viewer.id())));
    }

    private ResultActions command(Player player, String path, Map<String, Object> body) throws Exception {
        Map<String, Object> payload = new HashMap<>(body);
        payload.put("commandId", UUID.randomUUID().toString());
        return mockMvc.perform(post("/api/v1/worlds/" + worldId + path)
                .header("Authorization", TOKENS.get(player.id()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)));
    }
}
