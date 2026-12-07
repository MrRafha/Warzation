package com.warzation.realtime;

import static org.hamcrest.Matchers.equalTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.warzation.application.clock.ClockTestSupport;
import com.warzation.application.clock.ClockTestSupport.MutableClock;
import com.warzation.application.player.Player;
import com.warzation.application.world.WorldService;
import java.util.HashMap;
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

/**
 * Quartel do jogador (Docs/01, seção 9.1, parte 3a da Etapa A3): exército
 * inicial, treino com dinheiro e recursos, liberação pelo Quartel,
 * capacidade, reserva, dispensa e o desconto do Suprimento.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:army;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class ArmyTests {

    private static final Player P1 = new Player("jogador-1", "Jogador 1");
    private static final String TOKEN = "Bearer token-de-teste-jogador-1";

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

    @BeforeEach
    void soldier() {
        clock.set(ClockTestSupport.T0);
        String previous = worldService.account(P1).activeWorldId();
        if (previous != null) {
            worldService.leave(P1, UUID.randomUUID(), previous);
        }
        worldId = worldService.create(P1, UUID.randomUUID(), "nordeste-teste", "Mundo do quartel").world().id();
        worldService.join(P1, UUID.randomUUID(), worldId, "PI");
        jdbc.update("update world_players set skill_quartel = 1, skill_suprimento = 0 where world_id = ?", worldId);
    }

    @Test
    void trainsWithMoneyAndResourcesWithinTheCapacity() throws Exception {
        army().andExpect(status().isOk())
                .andExpect(jsonPath("$.capacity", equalTo(401)))
                .andExpect(jsonPath("$.reserveCapacity", equalTo(200)))
                .andExpect(jsonPath("$.mainUnits", equalTo(300)))
                .andExpect(jsonPath("$.power", equalTo(600)))
                .andExpect(jsonPath("$.units[0].unit", equalTo("INFANTARIA")))
                .andExpect(jsonPath("$.units[0].unlocked", equalTo(true)))
                .andExpect(jsonPath("$.units[1].unlocked", equalTo(false)));

        jdbc.update("update world_players set money = 0 where world_id = ?", worldId);
        train("INFANTARIA", 10).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_ENOUGH_MONEY")));
        jdbc.update("update world_players set money = 1000000 where world_id = ?", worldId);
        train("INFANTARIA", 10).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_ENOUGH_RESOURCES")));
        jdbc.update("update world_players set stock_couro = 2000, stock_ouro = 1000 where world_id = ?", worldId);
        train("INFANTARIA", 10).andExpect(status().isCreated())
                .andExpect(jsonPath("$.army.units[0].main", equalTo(210)))
                .andExpect(jsonPath("$.army.power", equalTo(610)));
        org.assertj.core.api.Assertions.assertThat(jdbc.queryForMap(
                "select money, stock_couro, stock_ouro from world_players where world_id = ?", worldId))
                .containsEntry("MONEY", 1_000_000L - 52_500L)
                .containsEntry("STOCK_COURO", 2_000L - 1_220L)
                .containsEntry("STOCK_OURO", 1_000L - 610L);

        train("TANQUE", 1).andExpect(status().isConflict()).andExpect(jsonPath("$.code", equalTo("UNIT_LOCKED")));
        // 310 de 401: mais 92 não cabem.
        train("INFANTARIA", 92).andExpect(status().isConflict()).andExpect(jsonPath("$.code", equalTo("ARMY_FULL")));
        train("INFANTARIA", 0).andExpect(status().isBadRequest());
    }

    @Test
    void movesToTheReserveDismissesAndGetsTheSupplyDiscount() throws Exception {
        command("/move", Map.of("unit", "INFANTARIA", "amount", 50, "to", "RESERVE")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.army.units[0].main", equalTo(150)))
                .andExpect(jsonPath("$.army.units[0].reserve", equalTo(50)))
                .andExpect(jsonPath("$.army.power", equalTo(550)));
        command("/move", Map.of("unit", "INFANTARIA", "amount", 151, "to", "RESERVE"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code", equalTo("NOT_ENOUGH_UNITS")));
        command("/move", Map.of("unit", "CACA", "amount", 100, "to", "LONGE")).andExpect(status().isBadRequest());
        command("/move", Map.of("unit", "INFANTARIA", "amount", 151, "to", "MAIN")).andExpect(status().isConflict());
        command("/move", Map.of("unit", "CACA", "amount", 100, "to", "RESERVE")).andExpect(status().isCreated());
        command("/move", Map.of("unit", "CACA", "amount", 51, "to", "RESERVE")).andExpect(status().isConflict());
        command("/dismiss", Map.of("unit", "INFANTARIA", "amount", 20)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.army.units[0].main", equalTo(130)));
        command("/train", Map.of("unit", "INFANTARIA", "amount", 51, "target", "RESERVE"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code", equalTo("ARMY_FULL")));

        // Suprimento 100: 5% a menos, arredondado para cima.
        jdbc.update("update world_players set skill_suprimento = 100 where world_id = ?", worldId);
        army().andExpect(jsonPath("$.discountBp", equalTo(500)))
                .andExpect(jsonPath("$.units[0].money", equalTo(4988)))
                .andExpect(jsonPath("$.units[0].resources.COURO", equalTo(116)));
    }

    private ResultActions army() throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/{w}/me/army", worldId).header("Authorization", TOKEN));
    }

    private ResultActions train(String unit, long amount) throws Exception {
        return command("/train", Map.of("unit", unit, "amount", amount));
    }

    private ResultActions command(String path, Map<String, Object> body) throws Exception {
        Map<String, Object> payload = new HashMap<>(body);
        payload.put("commandId", UUID.randomUUID().toString());
        return mockMvc.perform(post("/api/v1/worlds/" + worldId + "/me/army" + path)
                .header("Authorization", TOKEN)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)));
    }
}
