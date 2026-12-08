package com.warzation.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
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
 * Jornais: criar, equipe, publicação diária, manchete, assinantes e fechar (Docs/01, seção 10, parte 4d1).
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:newspaper;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class NewspaperTests {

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
        set(P1, "level", 10);
        set(P2, "level", 10);
        set(P1, "money", 250_000);
    }

    @Test
    void aNewspaperGrowsAStaffThatPostsOncePerDay() throws Exception {
        create(P3, "Gazeta").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NEWSPAPER_NOT_ALLOWED")));
        create(P1, "AB").andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.name").exists());
        String paper = objectMapper.readTree(create(P1, "Diário do Piauí").andExpect(status().isCreated())
                .andExpect(jsonPath("$.newspaper.myRole", equalTo("DONO")))
                .andExpect(jsonPath("$.newspaper.openSlots.EDITOR_CHEFE", equalTo(1)))
                .andReturn().getResponse().getContentAsString()).at("/newspaper/newspaper/id").asText();
        assertThat(column(P1, "money")).isEqualTo(150_000);
        create(P1, "Outro jornal").andExpect(status().isConflict());

        invite(P1, paper, P2, "EDITOR_CHEFE").andExpect(status().isCreated())
                .andExpect(jsonPath("$.newspaper.invites", hasSize(1)));
        invite(P1, paper, P3, "REPORTER").andExpect(status().isCreated());
        mockMvc.perform(get("/api/v1/worlds/{w}/newspapers", worldId).header("Authorization", TOKENS.get(P2.id())))
                .andExpect(jsonPath("$.invites[0].role", equalTo("EDITOR_CHEFE")))
                .andExpect(jsonPath("$.newspapers[0].name", equalTo("Diário do Piauí")));
        answer(P2, paper, true).andExpect(status().isCreated())
                .andExpect(jsonPath("$.newspaper.myRole", equalTo("EDITOR_CHEFE")))
                .andExpect(jsonPath("$.newspaper.openSlots.EDITOR_CHEFE", equalTo(0)));
        answer(P3, paper, true).andExpect(status().isCreated());
        invite(P2, paper, P1, "EDITOR").andExpect(status().isConflict());

        // Um texto por dia em nome do jornal, fora da recarga pessoal e sem mexer na reputação.
        String text = objectMapper.readTree(publishIn(P3, paper, "Chuva em Floriano").andExpect(status().isCreated())
                .andExpect(jsonPath("$.article.article.newspaperName", equalTo("Diário do Piauí")))
                .andReturn().getResponse().getContentAsString()).at("/article/article/id").asText();
        publishIn(P3, paper, "Mais chuva").andExpect(status().isConflict());
        command(P3, "/articles", Map.of("language", "PT", "title", "Meu artigo", "body", TEXT))
                .andExpect(status().isCreated());
        command(P2, "/articles/" + text + "/vote", Map.of("up", true)).andExpect(status().isCreated());
        assertThat(column(P3, "reputation")).isZero();

        headline(P3, paper, text).andExpect(status().isConflict());
        headline(P2, paper, text).andExpect(status().isCreated())
                .andExpect(jsonPath("$.newspaper.headline.id", equalTo(text)));
        command(P3, "/newspapers/" + paper + "/subscribe", Map.of("subscribe", true))
                .andExpect(status().isConflict());
        command(P2, "/newspapers/" + paper + "/subscribe", Map.of("subscribe", true)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.newspaper.newspaper.subscribers", equalTo(1)))
                .andExpect(jsonPath("$.newspaper.subscribed", equalTo(true)));

        command(P2, "/newspapers/" + paper + "/articles/" + text + "/withdraw", Map.of())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.newspaper.headline", nullValue()))
                .andExpect(jsonPath("$.newspaper.articles", hasSize(0)));
        // Retirar o texto não devolve a vez; ela volta na virada do dia.
        publishIn(P3, paper, "De novo").andExpect(status().isConflict());
        clock.advance(rules.dayDuration());
        dayClock.processWorld(worldId, clock.offsetNow());
        publishIn(P3, paper, "De novo").andExpect(status().isCreated());

        command(P3, "/newspapers/" + paper + "/staff/" + P3.id() + "/remove", Map.of())
                .andExpect(status().isCreated()).andExpect(jsonPath("$.newspaper.myRole", nullValue()));
        command(P2, "/newspapers/" + paper + "/close", Map.of()).andExpect(status().isConflict());
        command(P1, "/newspapers/" + paper + "/close", Map.of()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.newspaper.open", equalTo(false)))
                .andExpect(jsonPath("$.newspaper.staff", hasSize(0)));
        mockMvc.perform(get("/api/v1/worlds/{w}/newspapers", worldId).header("Authorization", TOKENS.get(P2.id())))
                .andExpect(jsonPath("$.newspapers", hasSize(0)))
                .andExpect(jsonPath("$.mine", nullValue()));
    }

    private ResultActions create(Player player, String name) throws Exception {
        return command(player, "/newspapers", Map.of("name", name, "slogan", "Notícias do sertão", "language", "PT"));
    }

    private ResultActions invite(Player player, String paper, Player who, String role) throws Exception {
        return command(player, "/newspapers/" + paper + "/invites", Map.of("accountId", who.id(), "role", role));
    }

    private ResultActions answer(Player player, String paper, boolean accept) throws Exception {
        return command(player, "/newspapers/" + paper + "/invites/answer", Map.of("accept", accept));
    }

    private ResultActions publishIn(Player player, String paper, String title) throws Exception {
        return command(player, "/newspapers/" + paper + "/articles", Map.of("title", title, "body", TEXT));
    }

    private ResultActions headline(Player player, String paper, String article) throws Exception {
        return command(player, "/newspapers/" + paper + "/headline", Map.of("articleId", article));
    }

    private static final String TEXT = "Floriano merece decidir o próprio destino. ".repeat(4);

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
