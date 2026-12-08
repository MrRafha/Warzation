package com.warzation.realtime;

import static org.hamcrest.Matchers.contains;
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

/** Eleições e parlamento (Docs/01, seções 8.1 e 8.4). */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:elections;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class ElectionTests {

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
    private TransactionTemplate transactions;

    @Autowired
    private MutableClock clock;

    @Autowired
    private com.warzation.domain.world.PlayerBadgeRepository badges;

    private String worldId;
    private String partyA;
    private String partyB;

    @BeforeEach
    void twoPartiesInPiaui() throws Exception {
        clock.set(ClockTestSupport.T0);
        for (Player player : List.of(P1, P2, P3)) {
            String previous = worldService.account(player).activeWorldId();
            if (previous != null) {
                worldService.leave(player, UUID.randomUUID(), previous);
            }
        }
        worldId = worldService.create(P1, UUID.randomUUID(), "nordeste-teste", "Mundo das eleições").world().id();
        for (Player player : List.of(P1, P2, P3)) {
            worldService.join(player, UUID.randomUUID(), worldId, "PI");
        }
        setLevel(P1, 20);
        setLevel(P2, 20);
        setLevel(P3, 14);
        partyA = found(P1, "Partido A");
        partyB = found(P2, "Partido B");
    }

    @Test
    void aFullElectionMakesAHeadOfStateAndAHamiltonParliament() throws Exception {
        // Primeira eleição: candidaturas abertas desde a criação do mundo; votação 24 h depois.
        politics(P1)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.governmentForm", equalTo("REPUBLICA")))
                .andExpect(jsonPath("$.head", nullValue()))
                .andExpect(jsonPath("$.parliamentSize", equalTo(50)))
                .andExpect(jsonPath("$.election.phase", equalTo("CANDIDATURA")))
                .andExpect(jsonPath("$.election.votingStartsAt", equalTo("2026-11-17T12:00:00Z")))
                .andExpect(jsonPath("$.election.presidential", hasSize(2)))
                .andExpect(jsonPath("$.parliament.seats", equalTo(0)));
        vote(P1, UUID.randomUUID(), "PI", "PRESIDENCIAL", partyA)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("ELECTION_NOT_OPEN")));

        clock.advance(Duration.ofHours(24));
        vote(P3, UUID.randomUUID(), "PI", "PRESIDENCIAL", partyA)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("LEVEL_REQUIRED")));
        setLevel(P3, 15);
        vote(P1, UUID.randomUUID(), "CE", "PRESIDENCIAL", partyA)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_CITIZEN")));

        UUID first = UUID.randomUUID();
        vote(P1, first, "PI", "PRESIDENCIAL", partyA).andExpect(status().isCreated());
        vote(P1, first, "PI", "PRESIDENCIAL", partyA)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", equalTo("DUPLICATE")));
        vote(P1, UUID.randomUUID(), "PI", "PRESIDENCIAL", partyB)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("ALREADY_VOTED")));
        vote(P1, UUID.randomUUID(), "PI", "PARLAMENTAR", partyA).andExpect(status().isCreated());
        vote(P2, UUID.randomUUID(), "PI", "PRESIDENCIAL", partyB).andExpect(status().isCreated());
        vote(P2, UUID.randomUUID(), "PI", "PARLAMENTAR", partyB).andExpect(status().isCreated());
        vote(P3, UUID.randomUUID(), "PI", "PRESIDENCIAL", partyA).andExpect(status().isCreated());
        vote(P3, UUID.randomUUID(), "PI", "PARLAMENTAR", partyB)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.politics.election.phase", equalTo("VOTACAO")))
                .andExpect(jsonPath("$.politics.myVotes.PARLAMENTAR", equalTo(partyB)))
                // Voto público: quem votou em quem.
                .andExpect(jsonPath("$.politics.election.presidential[0].partyName", equalTo("Partido A")))
                .andExpect(jsonPath("$.politics.election.presidential[0].votes", equalTo(2)))
                .andExpect(jsonPath("$.politics.election.presidential[0].voters[*].name",
                        contains("Jogador 1", "Jogador 3")));

        // Fim da votação: A tem 2 votos presidenciais; no parlamento, 1 voto para A e 2 para B.
        // Hamilton com 50 cadeiras: A 16,67 e B 33,33 → A 16 + resto 0,67 = 17; B 33.
        clock.advance(Duration.ofHours(24));
        politics(P3)
                .andExpect(jsonPath("$.head.name", equalTo("Jogador 1")))
                .andExpect(jsonPath("$.previous.phase", equalTo("ENCERRADA")))
                .andExpect(jsonPath("$.previous.president.accountId", equalTo(P1.id())))
                .andExpect(jsonPath("$.election.phase", equalTo("CANDIDATURA")))
                .andExpect(jsonPath("$.election.votingStartsAt", equalTo("2026-11-25T12:00:00Z")))
                .andExpect(jsonPath("$.parliament.seats", equalTo(50)))
                .andExpect(jsonPath("$.parliament.parties[0].partyName", equalTo("Partido B")))
                .andExpect(jsonPath("$.parliament.parties[0].seats", equalTo(33)))
                .andExpect(jsonPath("$.parliament.parties[0].deputies[*].name", contains("Jogador 2")))
                .andExpect(jsonPath("$.parliament.parties[0].vacant", equalTo(32)))
                .andExpect(jsonPath("$.parliament.parties[1].seats", equalTo(17)))
                .andExpect(jsonPath("$.parliament.parties[1].vacant", equalTo(16)));
        // Vencer a eleição dá a insígnia Chefe de Estado.
        org.assertj.core.api.Assertions.assertThat(badges.findById(new com.warzation.domain.world.PlayerBadge.Key(
                worldId, P1.id(), com.warzation.domain.world.Badge.CHEFE_DE_ESTADO))).isPresent();

        // Cadeira vaga vai para quem chega ao partido com nível 20; quem sai perde a cadeira.
        partyCommand(P3, "/" + partyA + "/join").andExpect(status().isCreated());
        politics(P3).andExpect(jsonPath("$.parliament.parties[1].vacant", equalTo(16)));
        setLevel(P3, 20);
        politics(P3)
                .andExpect(jsonPath("$.parliament.parties[1].deputies[*].name", contains("Jogador 1", "Jogador 3")))
                .andExpect(jsonPath("$.parliament.parties[1].vacant", equalTo(15)));
        partyCommand(P3, "/" + partyA + "/leave").andExpect(status().isCreated());
        politics(P3).andExpect(jsonPath("$.parliament.parties[1].vacant", equalTo(16)));
    }

    @Test
    void votesForAFallenCandidacyDoNotCountAndNoVotesKeepsTheGovernment() throws Exception {
        setLevel(P3, 15);
        clock.advance(Duration.ofHours(24));
        vote(P3, UUID.randomUUID(), "PI", "PRESIDENCIAL", partyA).andExpect(status().isCreated());
        vote(P3, UUID.randomUUID(), "PI", "PARLAMENTAR", partyA).andExpect(status().isCreated());
        vote(P2, UUID.randomUUID(), "PI", "PRESIDENCIAL", partyB).andExpect(status().isCreated());
        // O partido A se dissolve durante a votação: os votos dele não contam.
        partyCommand(P1, "/" + partyA + "/dissolve").andExpect(status().isCreated());

        clock.advance(Duration.ofHours(24));
        politics(P1)
                .andExpect(jsonPath("$.head.name", equalTo("Jogador 2")))
                .andExpect(jsonPath("$.previous.presidential[?(@.partyId == '" + partyA + "')].valid",
                        contains(false)))
                // O único voto parlamentar era de A: sem votos válidos, ninguém ganha cadeira.
                .andExpect(jsonPath("$.parliament.seats", equalTo(0)));

        // Semanas sem ninguém olhar: cada votação vencida fecha no horário, e sem votos o governo continua.
        clock.advance(Duration.ofDays(30));
        politics(P1)
                .andExpect(jsonPath("$.head.name", equalTo("Jogador 2")))
                .andExpect(jsonPath("$.previous.votingEndsAt", equalTo("2026-12-12T12:00:00Z")))
                .andExpect(jsonPath("$.election.votingStartsAt", equalTo("2026-12-19T12:00:00Z")));
    }

    private String found(Player player, String name) throws Exception {
        String body = command(player, "/parties", Map.of("name", name))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).at("/party/id").asText();
    }

    private void setLevel(Player player, int level) {
        transactions.executeWithoutResult(status -> {
            var me = players.findById(new WorldPlayerKey(worldId, player.id())).orElseThrow();
            ReflectionTestUtils.setField(me, "level", level);
        });
    }

    private ResultActions politics(Player viewer) throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/{w}/countries/PI/politics", worldId)
                .header("Authorization", TOKENS.get(viewer.id())));
    }

    private ResultActions vote(Player player, UUID commandId, String country, String kind, String partyId)
            throws Exception {
        return command(player, commandId, "/countries/" + country + "/vote", Map.of("kind", kind, "partyId", partyId));
    }

    private ResultActions partyCommand(Player player, String path) throws Exception {
        return command(player, "/parties" + path, Map.of());
    }

    private ResultActions command(Player player, String path, Map<String, Object> body) throws Exception {
        return command(player, UUID.randomUUID(), path, body);
    }

    private ResultActions command(Player player, UUID commandId, String path, Map<String, Object> body)
            throws Exception {
        Map<String, Object> payload = new HashMap<>(body);
        payload.put("commandId", commandId.toString());
        return mockMvc.perform(post("/api/v1/worlds/" + worldId + path)
                .header("Authorization", TOKENS.get(player.id()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)));
    }
}
