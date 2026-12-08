package com.warzation.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.warzation.application.clock.ClockTestSupport;
import com.warzation.application.clock.ClockTestSupport.MutableClock;
import com.warzation.application.player.Player;
import com.warzation.application.world.WorldService;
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

/** Missões diárias, tarefas de início e histórico de XP (Docs/01, seção 13, parte 5a da Etapa A5). */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:tasks;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class TaskTests {

    private static final Player P1 = new Player("jogador-1", "Jogador 1");
    private static final Map<String, String> TOKENS = Map.of("jogador-1", "Bearer token-de-teste-jogador-1");
    private static final String TEXT = "Um texto de artigo com mais de cem caracteres para contar como um artigo de"
            + " verdade na imprensa do mundo.";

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

    @Autowired
    private com.warzation.application.world.WorldEventLog eventLog;

    @Autowired
    private org.springframework.transaction.support.TransactionTemplate transactions;

    private String worldId;

    @BeforeEach
    void setUp() {
        clock.set(ClockTestSupport.T0);
        String previous = worldService.account(P1).activeWorldId();
        if (previous != null) {
            worldService.leave(P1, UUID.randomUUID(), previous);
        }
        worldId = worldService.create(P1, UUID.randomUUID(), "nordeste-teste", "Mundo das missões").world().id();
        worldService.join(P1, UUID.randomUUID(), worldId, "PI");
        jdbc.update("update world_players set level = 1, money = 0, diamonds = 0, xp = 0 where world_id = ?",
                worldId);
    }

    @Test
    void dailyTasksPayOncePerUtcDay() throws Exception {
        tasks().andExpect(jsonPath("$.daily[0].key", equalTo("TRABALHAR_1")))
                .andExpect(jsonPath("$.daily[0].progress", equalTo(0)))
                .andExpect(jsonPath("$.resetsAt", equalTo("2026-11-17T00:00:00Z")));
        claim("TRABALHAR_1").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("TASK_NOT_ALLOWED")));
        for (int i = 0; i < 3; i++) {
            event(com.warzation.domain.world.WorldEvent.WORKED);
        }
        long money = column("money");
        claim("TRABALHAR_1").andExpect(status().isCreated());
        claim("TRABALHAR_3").andExpect(status().isCreated())
                .andExpect(jsonPath("$.tasks.daily[1].claimed", equalTo(true)))
                .andExpect(jsonPath("$.tasks.xp24h", equalTo(200)))
                .andExpect(jsonPath("$.tasks.xpHistory[0].source", equalTo("MISSAO")));
        claim("TRABALHAR_1").andExpect(status().isConflict());
        claim("TRABALHAR_5").andExpect(status().isConflict());
        claim("LEITOR").andExpect(status().isConflict());
        assertThat(column("money") - money).isEqualTo(25_000);

        clock.advance(Duration.ofHours(12));
        tasks().andExpect(jsonPath("$.daily[0].progress", equalTo(0)))
                .andExpect(jsonPath("$.daily[0].claimed", equalTo(false)));
    }

    @Test
    void starterTasksPayInOrderWithoutXp() throws Exception {
        tasks().andExpect(jsonPath("$.starter.key", equalTo("TRABALHAR")))
                .andExpect(jsonPath("$.starter.step", equalTo(1)));
        event(com.warzation.domain.world.WorldEvent.WORKED);
        tasks().andExpect(jsonPath("$.starterJustDone[0]", equalTo("TRABALHAR")))
                .andExpect(jsonPath("$.starter.key", equalTo("OPERACAO")));
        // Operação e partido contam o que o jogador já tem: as duas saem juntas.
        jdbc.update("update world_players set party_id = 'partido-x' where world_id = ?", worldId);
        command("/wars/operation", Map.of()).andExpect(status().isOk());
        tasks().andExpect(jsonPath("$.starterJustDone", hasSize(2)))
                .andExpect(jsonPath("$.starter.key", equalTo("EXPLORAR")));
        jdbc.update("update world_players set party_id = null where world_id = ?", worldId);
        explore("MAPA");
        explore("PARLAMENTO").andExpect(jsonPath("$.starter.explored", hasSize(2)));
        explore("ELEICOES").andExpect(jsonPath("$.starterJustDone[0]", equalTo("EXPLORAR")))
                .andExpect(jsonPath("$.starter.key", equalTo("ARTIGO")));
        command("/articles", Map.of("language", "PT", "title", "Primeiro", "body", TEXT))
                .andExpect(status().isCreated());
        event(com.warzation.domain.world.WorldEvent.SKILL_UPGRADE_STARTED);
        tasks().andExpect(jsonPath("$.starterJustDone", hasSize(2)))
                .andExpect(jsonPath("$.starter").doesNotExist());
        assertThat(column("diamonds")).isEqualTo(1_250);
        // As tarefas de início não dão XP; o que houver veio do golpe da operação.
        assertThat(jdbc.queryForObject("select count(*) from xp_gains where world_id = ? and source <> 'GUERRA'",
                Long.class, worldId)).isZero();
    }

    private void event(String type) {
        transactions.executeWithoutResult(status -> eventLog.record(worldId, type, P1.id(), null,
                clock.offsetNow(), Map.of()));
    }

    private ResultActions tasks() throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/{w}/tasks", worldId).header("Authorization", TOKENS.get(P1.id())));
    }

    private ResultActions claim(String key) throws Exception {
        return command("/tasks/claim", Map.of("key", key));
    }

    private ResultActions explore(String page) throws Exception {
        return mockMvc.perform(post("/api/v1/worlds/" + worldId + "/tasks/explore")
                .header("Authorization", TOKENS.get(P1.id())).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("page", page))));
    }

    private long column(String column) {
        return jdbc.queryForObject("select " + column + " from world_players where world_id = ? and account_id = ?",
                Long.class, worldId, P1.id());
    }

    private ResultActions command(String path, Map<String, Object> body) throws Exception {
        Map<String, Object> payload = new HashMap<>(body);
        payload.put("commandId", UUID.randomUUID().toString());
        return mockMvc.perform(post("/api/v1/worlds/" + worldId + path)
                .header("Authorization", TOKENS.get(P1.id()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)));
    }
}
