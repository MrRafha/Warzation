package com.warzation.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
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
import com.warzation.domain.politics.GovernmentForm;
import com.warzation.domain.world.WorldCountryRepository;
import com.warzation.domain.world.WorldKey;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Chat do país e anúncio (Docs/01, seção 12, parte 7a da Etapa A2): só
 * cidadãos, espera entre mensagens, denúncia e moderação pelo governo.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:chat;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class CountryChatTests {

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
    private WorldPlayerRepository players;

    @Autowired
    private WorldCountryRepository countries;


    @Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Autowired
    private TransactionTemplate transactions;

    @Autowired
    private MutableClock clock;


    private String worldId;

    /** Jogadores 1 e 2 no Piauí, com o 1 de chefe de Estado; o Jogador 3 é do Ceará. */
    @BeforeEach
    void citizens() {
        clock.set(ClockTestSupport.T0);
        for (Player player : List.of(P1, P2, P3)) {
            String previous = worldService.account(player).activeWorldId();
            if (previous != null) {
                worldService.leave(player, UUID.randomUUID(), previous);
            }
        }
        worldId = worldService.create(P1, UUID.randomUUID(), "nordeste-teste", "Mundo do chat").world().id();
        worldService.join(P1, UUID.randomUUID(), worldId, "PI");
        worldService.join(P2, UUID.randomUUID(), worldId, "PI");
        worldService.join(P3, UUID.randomUUID(), worldId, "CE");
        transactions.executeWithoutResult(status ->
                countries.findById(new WorldKey(worldId, "PI")).orElseThrow().setHead(P1.id()));
    }

    @Test
    void citizensTalkReportAndTheGovernmentModeratesAndAnnounces() throws Exception {
        chat(P3).andExpect(status().isForbidden()).andExpect(jsonPath("$.code", equalTo("NOT_COUNTRY_MEMBER")));
        say(P3, UUID.randomUUID(), "Oi").andExpect(status().isForbidden());

        say(P2, UUID.randomUUID(), "   ").andExpect(status().isBadRequest());
        say(P2, UUID.randomUUID(), "x".repeat(301)).andExpect(status().isBadRequest());
        UUID first = UUID.randomUUID();
        say(P2, first, "  Bom dia, Piauí  ").andExpect(status().isCreated())
                .andExpect(jsonPath("$.chat.messages[0].body", equalTo("Bom dia, Piauí")))
                .andExpect(jsonPath("$.chat.messages[0].author.name", equalTo("Jogador 2")))
                .andExpect(jsonPath("$.chat.nextPostAt", notNullValue()));
        say(P2, first, "  Bom dia, Piauí  ").andExpect(status().isOk());
        say(P2, UUID.randomUUID(), "De novo").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("CHAT_COOLDOWN")));
        clock.advance(Duration.ofSeconds(10));
        say(P2, UUID.randomUUID(), "Agora sim").andExpect(status().isCreated())
                .andExpect(jsonPath("$.chat.messages", hasSize(2)));
        String message = first.toString();

        // Denúncia: uma por pessoa, não na própria mensagem; o número só para o governo.
        command(P2, "/chat/" + message + "/report").andExpect(status().isBadRequest());
        command(P1, "/chat/" + message + "/report").andExpect(status().isCreated())
                .andExpect(jsonPath("$.chat.messages[0].reportedByMe", equalTo(true)))
                .andExpect(jsonPath("$.chat.messages[0].reports", equalTo(1)))
                .andExpect(jsonPath("$.chat.moderator", equalTo(true)));
        command(P1, "/chat/" + message + "/report").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("ALREADY_REPORTED")));
        chat(P2).andExpect(jsonPath("$.moderator", equalTo(false)))
                .andExpect(jsonPath("$.messages[0].reports", nullValue()));

        // Moderação e anúncio: só o governo.
        command(P2, "/chat/" + message + "/remove").andExpect(status().isForbidden());
        command(P1, "/chat/" + message + "/remove").andExpect(status().isCreated())
                .andExpect(jsonPath("$.chat.messages", hasSize(1)))
                .andExpect(jsonPath("$.chat.messages[0].body", equalTo("Agora sim")));
        announce(P2, "Ordem").andExpect(status().isForbidden());
        announce(P1, "x".repeat(501)).andExpect(status().isBadRequest());
        announce(P1, "Eleição no domingo").andExpect(status().isCreated());
        chat(P2).andExpect(jsonPath("$.announcement.text", equalTo("Eleição no domingo")))
                .andExpect(jsonPath("$.announcement.author.accountId", equalTo(P1.id())));
        announce(P1, "").andExpect(status().isCreated()).andExpect(jsonPath("$.chat.announcement", nullValue()));
    }

    // ------------------------------------------------------------- auxiliares

    private ResultActions chat(Player viewer) throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/{w}/countries/PI/chat", worldId)
                .header("Authorization", TOKENS.get(viewer.id())));
    }

    private ResultActions say(Player player, UUID commandId, String body) throws Exception {
        return send(player, "/countries/PI/chat", Map.of("commandId", commandId.toString(), "body", body));
    }

    private ResultActions command(Player player, String path) throws Exception {
        return send(player, "/countries/PI" + path, Map.of("commandId", UUID.randomUUID().toString()));
    }

    private ResultActions announce(Player player, String text) throws Exception {
        return send(player, "/countries/PI/announcement",
                Map.of("commandId", UUID.randomUUID().toString(), "text", text));
    }

    private ResultActions send(Player player, String path, Map<String, Object> body) throws Exception {
        return mockMvc.perform(post("/api/v1/worlds/" + worldId + path)
                .header("Authorization", TOKENS.get(player.id()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }
}
