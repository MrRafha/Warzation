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

/**
 * Artigos, votos, comentários e prêmio diário (Docs/01, seção 10, parte 4c da Etapa A4).
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:press;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class PressTests {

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

    @Autowired
    private com.warzation.application.rules.GameRules rules;

    @Autowired
    private com.warzation.application.clock.DayClock dayClock;

    private String worldId;

    @BeforeEach
    void press() {
        clock.set(ClockTestSupport.T0);
        for (Player player : List.of(P1, P2, P3)) {
            String previous = worldService.account(player).activeWorldId();
            if (previous != null) {
                worldService.leave(player, UUID.randomUUID(), previous);
            }
        }
        worldId = worldService.create(P1, UUID.randomUUID(), "nordeste-teste", "Mundo da imprensa").world().id();
        worldService.join(P1, UUID.randomUUID(), worldId, "PI");
        worldService.join(P2, UUID.randomUUID(), worldId, "CE");
        worldService.join(P3, UUID.randomUUID(), worldId, "CE");
        jdbc.update("update world_players set level = 1, diamonds = 0, passive_propaganda = 0 where world_id = ?",
                worldId);
        set(P2, "level", 20);
    }

    @Test
    void weightedVotesBecomeReputationAndTheDayPrizeGoesToTheBest() throws Exception {
        publish(P1, "XX", "Título", TEXT).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.language").exists());
        String article = objectMapper.readTree(publish(P1, "PT", "Floriano livre", TEXT)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.article.mine", equalTo(true)))
                .andExpect(jsonPath("$.article.voteProblem", equalTo("não se vota no próprio artigo")))
                .andReturn().getResponse().getContentAsString()).at("/article/article/id").asText();
        publish(P1, "PT", "Outro artigo", TEXT).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("PRESS_NOT_ALLOWED")));

        // Nível 20 vota com peso 5; nível 1, com peso 1.
        vote(P2, article, true).andExpect(status().isCreated())
                .andExpect(jsonPath("$.article.article.score", equalTo(5)))
                .andExpect(jsonPath("$.article.article.myVote", equalTo(true)))
                .andExpect(jsonPath("$.article.voteProblem", equalTo("você já votou neste artigo")));
        vote(P3, article, false).andExpect(status().isCreated())
                .andExpect(jsonPath("$.article.article.score", equalTo(4)));
        vote(P2, article, false).andExpect(status().isConflict());
        vote(P1, article, true).andExpect(status().isConflict());
        assertThat(column(P1, "reputation")).isEqualTo(4);

        String comment = objectMapper.readTree(command(P3, "/articles/" + article + "/comments",
                Map.of("body", "Concordo")).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()).at("/article/comments/0/id").asText();
        command(P2, "/articles/" + article + "/comments", Map.of("body", "Eu não", "parentId", comment))
                .andExpect(jsonPath("$.article.comments[1].parentId", equalTo(comment)))
                .andExpect(jsonPath("$.article.article.comments", equalTo(2)));
        command(P1, "/comments/" + comment + "/like", Map.of()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.article.comments[0].likes", equalTo(1)))
                .andExpect(jsonPath("$.article.comments[0].liked", equalTo(true)));
        command(P1, "/comments/" + comment + "/like", Map.of()).andExpect(status().isConflict());

        command(P2, "/articles/" + article + "/edit", Map.of("title", "Meu", "body", TEXT))
                .andExpect(status().isConflict());
        command(P1, "/articles/" + article + "/edit", Map.of("title", "Floriano livre já", "body", TEXT))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.article.article.title", equalTo("Floriano livre já")))
                .andExpect(jsonPath("$.article.article.editedAt").exists());

        // Outro idioma do prêmio: o melhor de cada um leva 250; o primeiro de todos, 500.
        String english = objectMapper.readTree(publish(P2, "EN", "Free Floriano", TEXT).andReturn().getResponse()
                .getContentAsString()).at("/article/article/id").asText();
        vote(P1, english, true).andExpect(status().isCreated());
        // Russo se escreve, mas não concorre ao prêmio.
        String russian = objectMapper.readTree(publish(P3, "RU", "Свободу Флориано", TEXT).andReturn()
                .getResponse().getContentAsString()).at("/article/article/id").asText();
        vote(P1, russian, true).andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/worlds/{w}/articles", worldId).param("sort", "EM_ALTA")
                .header("Authorization", TOKENS.get(P3.id())))
                .andExpect(jsonPath("$.articles", hasSize(3)))
                .andExpect(jsonPath("$.articles[0].id", equalTo(article)))
                .andExpect(jsonPath("$.nextArticleAt").exists())
                .andExpect(jsonPath("$.myWeight", equalTo(1)));

        clock.advance(rules.dayDuration());
        dayClock.processWorld(worldId, clock.offsetNow());
        assertThat(column(P1, "diamonds")).isEqualTo(500);
        assertThat(column(P2, "diamonds")).isEqualTo(250);
        assertThat(column(P3, "diamonds")).isZero();
        mockMvc.perform(get("/api/v1/worlds/{w}/articles/{a}", worldId, article)
                .header("Authorization", TOKENS.get(P3.id())))
                .andExpect(jsonPath("$.article.prize", equalTo(500)));
    }

    private static final String TEXT = "Floriano merece decidir o próprio destino. ".repeat(4);

    private ResultActions publish(Player player, String language, String title, String body) throws Exception {
        return command(player, "/articles", Map.of("language", language, "title", title, "body", body));
    }

    private ResultActions vote(Player player, String article, boolean up) throws Exception {
        return command(player, "/articles/" + article + "/vote", Map.of("up", up));
    }

    private void set(Player player, String column, long value) {
        jdbc.update("update world_players set " + column + " = ? where world_id = ? and account_id = ?", value,
                worldId, player.id());
    }

    private long column(Player player, String column) {
        return jdbc.queryForObject("select " + column + " from world_players where world_id = ? and account_id = ?",
                Long.class, worldId, player.id());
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
