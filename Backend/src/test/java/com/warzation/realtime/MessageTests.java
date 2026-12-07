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
import com.warzation.domain.politics.CabinetMember;
import com.warzation.domain.politics.CabinetMemberRepository;
import com.warzation.domain.politics.CabinetRole;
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
 * Mensagens privadas e mensagem de Estado (Docs/01, seções 8.6 e 12, parte
 * 7b da Etapa A2).
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:messages;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class MessageTests {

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
    private CabinetMemberRepository cabinet;


    @Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Autowired
    private TransactionTemplate transactions;

    @Autowired
    private MutableClock clock;


    private String worldId;

    /** Jogadores 1 e 2 no Piauí, com o 2 de Ministro do Interior; o Jogador 3 é do Ceará. */
    @BeforeEach
    void players() {
        clock.set(ClockTestSupport.T0);
        for (Player player : List.of(P1, P2, P3)) {
            String previous = worldService.account(player).activeWorldId();
            if (previous != null) {
                worldService.leave(player, UUID.randomUUID(), previous);
            }
        }
        worldId = worldService.create(P1, UUID.randomUUID(), "nordeste-teste", "Mundo das cartas").world().id();
        worldService.join(P1, UUID.randomUUID(), worldId, "PI");
        worldService.join(P2, UUID.randomUUID(), worldId, "PI");
        worldService.join(P3, UUID.randomUUID(), worldId, "CE");
        transactions.executeWithoutResult(status ->
                cabinet.save(new CabinetMember(worldId, "PI", CabinetRole.INTERIOR, P2.id(), clock.offsetNow())));
    }

    @Test
    void playersWriteToEachOtherAndTheInteriorMinisterWritesToTheCountry() throws Exception {
        inbox(P1).andExpect(jsonPath("$.contacts", hasSize(2)))
                .andExpect(jsonPath("$.contacts[?(@.accountId == 'jogador-3')].countryName",
                        equalTo(List.of("Ceará"))))
                .andExpect(jsonPath("$.stateMessage", nullValue()));
        send(P1, P1.id(), "Eu").andExpect(status().isBadRequest());
        send(P1, "ninguem", "Oi").andExpect(status().isBadRequest());
        send(P1, P3.id(), "  ").andExpect(status().isBadRequest());
        UUID first = UUID.randomUUID();
        send(P1, first, P3.id(), "Paz entre Piauí e Ceará?").andExpect(status().isCreated())
                .andExpect(jsonPath("$.inbox.messages[0].to.accountId", equalTo(P3.id())))
                .andExpect(jsonPath("$.inbox.messages[0].unread", equalTo(false)))
                .andExpect(jsonPath("$.inbox.nextSendAt", notNullValue()));
        send(P1, first, P3.id(), "Paz entre Piauí e Ceará?").andExpect(status().isOk());
        send(P1, P3.id(), "De novo").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("CHAT_COOLDOWN")));

        inbox(P3).andExpect(jsonPath("$.unread", equalTo(1)))
                .andExpect(jsonPath("$.messages[0].from.name", equalTo("Jogador 1")))
                .andExpect(jsonPath("$.messages[0].unread", equalTo(true)));
        command(P3, "/messages/read", Map.of()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.inbox.unread", equalTo(0)));

        // Mensagem de Estado: só o Ministro do Interior, uma por dia, para os cidadãos do país.
        command(P1, "/countries/PI/state-message", Map.of("body", "Oi")).andExpect(status().isForbidden());
        inbox(P2).andExpect(jsonPath("$.stateMessage.countryName", equalTo("Piauí")))
                .andExpect(jsonPath("$.stateMessage.nextAt", nullValue()));
        command(P2, "/countries/PI/state-message", Map.of("body", "x".repeat(201)))
                .andExpect(status().isBadRequest());
        clock.advance(Duration.ofMinutes(1));
        command(P2, "/countries/PI/state-message", Map.of("body", "Reunião às 20h"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.inbox.stateMessage.nextAt", notNullValue()));
        command(P2, "/countries/PI/state-message", Map.of("body", "Outra")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("STATE_MESSAGE_SENT")));
        inbox(P1).andExpect(jsonPath("$.unread", equalTo(1)))
                .andExpect(jsonPath("$.messages[0].stateCountry", equalTo("Piauí")))
                .andExpect(jsonPath("$.messages[0].body", equalTo("Reunião às 20h")));
        inbox(P3).andExpect(jsonPath("$.messages", hasSize(1)));
        clock.advance(Duration.ofHours(24));
        command(P2, "/countries/PI/state-message", Map.of("body", "Outra")).andExpect(status().isCreated());
    }

    // ------------------------------------------------------------- auxiliares

    private ResultActions inbox(Player viewer) throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/{w}/messages", worldId)
                .header("Authorization", TOKENS.get(viewer.id())));
    }

    private ResultActions send(Player player, String to, String body) throws Exception {
        return send(player, UUID.randomUUID(), to, body);
    }

    private ResultActions send(Player player, UUID commandId, String to, String body) throws Exception {
        return perform(player, "/messages", Map.of("commandId", commandId.toString(), "toAccountId", to,
                "body", body));
    }

    private ResultActions command(Player player, String path, Map<String, Object> body) throws Exception {
        Map<String, Object> payload = new HashMap<>(body);
        payload.put("commandId", UUID.randomUUID().toString());
        return perform(player, path, payload);
    }

    private ResultActions perform(Player player, String path, Map<String, Object> body) throws Exception {
        return mockMvc.perform(post("/api/v1/worlds/" + worldId + path)
                .header("Authorization", TOKENS.get(player.id()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }
}
