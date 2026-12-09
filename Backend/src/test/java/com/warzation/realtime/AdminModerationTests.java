package com.warzation.realtime;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.warzation.application.clock.ClockTestSupport;
import com.warzation.application.clock.ClockTestSupport.MutableClock;
import com.warzation.application.player.Player;
import com.warzation.application.world.WorldService;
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

/**
 * Moderação e ajustes do painel do admin (Docs/06, seções 8.2 e 8.3):
 * expulsar, banir e liberar conta, apagar mensagem do chat do país e artigo,
 * dar ou tirar dinheiro e aviso para todos.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:adminmoderation;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class AdminModerationTests {

    private static final String ADMIN = "token-de-teste-admin";
    private static final Player P1 = new Player("jogador-1", "Jogador 1");
    private static final Player P2 = new Player("jogador-2", "Jogador 2");
    private static final String TOKEN_1 = "Bearer token-de-teste-jogador-1";
    private static final String TOKEN_2 = "Bearer token-de-teste-jogador-2";
    private static final String TEXT = "Um texto qualquer para a imprensa do mundo de teste. ".repeat(4);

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
    void world() {
        clock.set(ClockTestSupport.T0);
        jdbc.update("UPDATE accounts SET banned_at = NULL, ban_reason = NULL");
        for (Player player : List.of(P1, P2)) {
            String previous = worldService.account(player).activeWorldId();
            if (previous != null) {
                worldService.leave(player, UUID.randomUUID(), previous);
            }
        }
        worldId = worldService.create(P1, UUID.randomUUID(), "nordeste-teste", "Mundo da moderação").world().id();
        worldService.join(P1, UUID.randomUUID(), worldId, "PI");
        worldService.join(P2, UUID.randomUUID(), worldId, "PI");
        jdbc.update("UPDATE world_players SET level = 30, money = 100000 WHERE world_id = ?", worldId);
    }

    @Test
    void kickedPlayerCanComeBackButBannedCannot() throws Exception {
        admin(post("/api/v1/admin/worlds/{id}/players/{acc}/kick", worldId, "jogador-2"), "errado")
                .andExpect(status().isUnauthorized());
        admin(post("/api/v1/admin/worlds/{id}/players/{acc}/kick", worldId, "jogador-2"), ADMIN)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.accountId == 'jogador-2')].leftAt", hasSize(1)));
        mockMvc.perform(get("/api/v1/accounts/me").header("Authorization", TOKEN_2))
                .andExpect(jsonPath("$.activeWorldId").value(org.hamcrest.Matchers.nullValue()));
        enter(TOKEN_2).andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/admin/accounts/{acc}/ban", "jogador-2").header("X-Admin-Token", ADMIN)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("reason", "ofensas no chat"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reason", equalTo("ofensas no chat")));
        enter(TOKEN_2).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code", equalTo("BANNED")));
        admin(get("/api/v1/admin/worlds/{id}/players", worldId), ADMIN)
                .andExpect(jsonPath("$[?(@.accountId == 'jogador-2')].banned", hasItem(true)));
        admin(get("/api/v1/admin/bans"), ADMIN)
                .andExpect(jsonPath("$[*].accountId", hasItem("jogador-2")));

        admin(post("/api/v1/admin/accounts/{acc}/unban", "jogador-2"), ADMIN)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].accountId", not(hasItem("jogador-2"))));
        enter(TOKEN_2).andExpect(status().isCreated());
        mockMvc.perform(get("/api/v1/worlds/{id}/events", worldId))
                .andExpect(jsonPath("$[*].type", hasItem("PLAYER_KICKED")))
                .andExpect(jsonPath("$[*].type", hasItem("PLAYER_BANNED")));
    }

    @Test
    void adminRemovesChatMessagesAndArticles() throws Exception {
        command(TOKEN_2, "/countries/PI/chat", Map.of("body", "mensagem ofensiva")).andExpect(status().isCreated());
        command(TOKEN_1, "/countries/PI/chat", Map.of("body", "bom dia")).andExpect(status().isCreated());
        JsonNode chat = json(admin(get("/api/v1/admin/worlds/{id}/chat", worldId), ADMIN).andExpect(status().isOk()));
        String offensive = null;
        for (JsonNode line : chat) {
            if (line.path("body").asText().equals("mensagem ofensiva")) {
                offensive = line.path("id").asText();
            }
        }
        command(TOKEN_1, "/countries/PI/chat/" + offensive + "/report", Map.of()).andExpect(status().isCreated());
        // A denunciada vem primeiro, com a contagem.
        admin(get("/api/v1/admin/worlds/{id}/chat", worldId), ADMIN)
                .andExpect(jsonPath("$[0].id", equalTo(offensive)))
                .andExpect(jsonPath("$[0].reports", equalTo(1)))
                .andExpect(jsonPath("$[0].countryId", equalTo("PI")));
        admin(post("/api/v1/admin/worlds/{id}/chat/{m}/remove", worldId, offensive), ADMIN)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].body", equalTo("bom dia")));
        mockMvc.perform(get("/api/v1/worlds/{id}/countries/PI/chat", worldId).header("Authorization", TOKEN_1))
                .andExpect(jsonPath("$.messages[*].body", not(hasItem("mensagem ofensiva"))));

        command(TOKEN_2, "/articles", Map.of("language", "PT", "title", "Texto ruim", "body", TEXT))
                .andExpect(status().isCreated());
        JsonNode articles = json(admin(get("/api/v1/admin/worlds/{id}/articles", worldId), ADMIN)
                .andExpect(jsonPath("$[0].title", equalTo("Texto ruim")))
                .andExpect(jsonPath("$[0].authorId", equalTo("jogador-2"))));
        String articleId = articles.get(0).path("id").asText();
        admin(post("/api/v1/admin/worlds/{id}/articles/{a}/delete", worldId, articleId), ADMIN)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(get("/api/v1/worlds/{id}/articles/{a}", worldId, articleId).header("Authorization", TOKEN_1))
                .andExpect(status().is4xxClientError());
        admin(post("/api/v1/admin/worlds/{id}/articles/{a}/delete", worldId, articleId), ADMIN)
                .andExpect(status().isNotFound());
    }

    @Test
    void adminAdjustsMoneyAndPostsANoticeForEveryone() throws Exception {
        adminJson(post("/api/v1/admin/worlds/{id}/players/{acc}/money", worldId, "jogador-1"), "errado",
                Map.of("amount", 500, "reason", "x")).andExpect(status().isUnauthorized());
        adminJson(post("/api/v1/admin/worlds/{id}/players/{acc}/money", worldId, "jogador-1"), ADMIN,
                Map.of("amount", 2500, "reason", "compensação do bug do mercado"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.money", equalTo(102500)));
        adminJson(post("/api/v1/admin/worlds/{id}/players/{acc}/money", worldId, "jogador-1"), ADMIN,
                Map.of("amount", -2500, "reason", "estorno"))
                .andExpect(jsonPath("$.money", equalTo(100000)));
        // Não deixa o saldo negativo; motivo e valor são obrigatórios.
        adminJson(post("/api/v1/admin/worlds/{id}/players/{acc}/money", worldId, "jogador-1"), ADMIN,
                Map.of("amount", -100001, "reason", "demais"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_ENOUGH_MONEY")));
        adminJson(post("/api/v1/admin/worlds/{id}/players/{acc}/money", worldId, "jogador-1"), ADMIN,
                Map.of("amount", 10, "reason", " ")).andExpect(status().isBadRequest());
        adminJson(post("/api/v1/admin/worlds/{id}/players/{acc}/money", worldId, "jogador-1"), ADMIN,
                Map.of("amount", 0, "reason", "nada")).andExpect(status().isBadRequest());
        adminJson(post("/api/v1/admin/worlds/{id}/players/{acc}/money", worldId, "ninguem"), ADMIN,
                Map.of("amount", 10, "reason", "x")).andExpect(status().isNotFound());

        adminJson(post("/api/v1/admin/worlds/{id}/notice", worldId), ADMIN,
                Map.of("text", "  Manutenção hoje às 22h  "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notice.text", equalTo("Manutenção hoje às 22h")));
        mockMvc.perform(get("/api/v1/worlds/{id}", worldId))
                .andExpect(jsonPath("$.notice.text", equalTo("Manutenção hoje às 22h")))
                .andExpect(jsonPath("$.notice.at").exists());
        adminJson(post("/api/v1/admin/worlds/{id}/notice", worldId), ADMIN, Map.of("text", ""))
                .andExpect(jsonPath("$.notice").value(org.hamcrest.Matchers.nullValue()));
        mockMvc.perform(get("/api/v1/worlds/{id}/events", worldId))
                .andExpect(jsonPath("$[*].type", hasItem("ADMIN_MONEY")))
                .andExpect(jsonPath("$[*].type", hasItem("ADMIN_NOTICE")));
    }

    @Test
    void adminGivesAndTakesDiamondsWithAReason() throws Exception {
        String path = "/api/v1/admin/worlds/{id}/players/{acc}/diamonds";
        adminJson(post(path, worldId, "jogador-1"), "errado", Map.of("amount", 50, "reason", "x"))
                .andExpect(status().isUnauthorized());
        adminJson(post(path, worldId, "jogador-1"), ADMIN, Map.of("amount", 300, "reason", "prêmio do evento"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.diamonds", equalTo(300)));
        adminJson(post(path, worldId, "jogador-1"), ADMIN, Map.of("amount", -100, "reason", "estorno"))
                .andExpect(jsonPath("$.diamonds", equalTo(200)));
        // Não deixa o saldo negativo; motivo e valor são obrigatórios.
        adminJson(post(path, worldId, "jogador-1"), ADMIN, Map.of("amount", -201, "reason", "demais"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_ENOUGH_DIAMONDS")));
        adminJson(post(path, worldId, "jogador-1"), ADMIN, Map.of("amount", 10, "reason", " "))
                .andExpect(status().isBadRequest());
        adminJson(post(path, worldId, "jogador-1"), ADMIN, Map.of("amount", 0, "reason", "nada"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/worlds/{id}/events", worldId))
                .andExpect(jsonPath("$[*].type", hasItem("ADMIN_DIAMONDS")));
    }

    @Test
    void adminPutsACitizenAsHeadOfStateOrGovernor() throws Exception {
        String offices = "/api/v1/admin/worlds/{id}/players/{acc}/offices";
        admin(get(offices, worldId, "jogador-1"), "errado").andExpect(status().isUnauthorized());
        String country = objectMapper.readTree(admin(get(offices, worldId, "jogador-1"), ADMIN)
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("countryId").asText();

        admin(post("/api/v1/admin/worlds/{id}/players/{acc}/head", worldId, "jogador-1"), ADMIN)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.headId", equalTo("jogador-1")));
        String province = objectMapper.readTree(admin(get(offices, worldId, "jogador-1"), ADMIN)
                .andReturn().getResponse().getContentAsString()).at("/provinces/0/id").asText();
        adminJson(post("/api/v1/admin/worlds/{id}/players/{acc}/governor", worldId, "jogador-1"), ADMIN,
                Map.of("provinceId", province))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.provinces[0].governorId", equalTo("jogador-1")));
        // Província de outro país: o governador precisa ser cidadão de lá.
        String foreign = jdbc.queryForObject("select id from world_provinces where world_id = ? and country_id <> ?"
                + " order by id limit 1", String.class, worldId, country);
        adminJson(post("/api/v1/admin/worlds/{id}/players/{acc}/governor", worldId, "jogador-1"), ADMIN,
                Map.of("provinceId", foreign)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_CITIZEN")));
        mockMvc.perform(get("/api/v1/worlds/{id}/events", worldId))
                .andExpect(jsonPath("$[*].type", hasItem("ADMIN_OFFICE")));
    }

    private ResultActions adminJson(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
            String token, Map<String, Object> body) throws Exception {
        return mockMvc.perform(request.header("X-Admin-Token", token).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private ResultActions admin(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
            String token) throws Exception {
        return mockMvc.perform(request.header("X-Admin-Token", token));
    }

    private ResultActions enter(String token) throws Exception {
        return mockMvc.perform(post("/api/v1/enter").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("commandId", UUID.randomUUID().toString()))));
    }

    private ResultActions command(String token, String path, Map<String, Object> body) throws Exception {
        Map<String, Object> full = new java.util.HashMap<>(body);
        full.put("commandId", UUID.randomUUID().toString());
        return mockMvc.perform(post("/api/v1/worlds/" + worldId + path).header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(full)));
    }

    private JsonNode json(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }
}
