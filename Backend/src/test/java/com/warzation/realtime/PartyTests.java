package com.warzation.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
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

/** Partidos políticos (Docs/01, seção 8.2). */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:parties;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class PartyTests {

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

    private String worldId;

    @BeforeEach
    void threePiauiensesInANewWorld() {
        clock.set(ClockTestSupport.T0);
        for (Player player : List.of(P1, P2, P3)) {
            String previous = worldService.account(player).activeWorldId();
            if (previous != null) {
                worldService.leave(player, UUID.randomUUID(), previous);
            }
        }
        worldId = worldService.create(P1, UUID.randomUUID(), "nordeste-teste", "Mundo dos partidos").world().id();
        for (Player player : List.of(P1, P2, P3)) {
            worldService.join(player, UUID.randomUUID(), worldId, "PI");
        }
        setLevel(P1, 20);
        transactions.executeWithoutResult(status -> {
            var me = players.findById(new WorldPlayerKey(worldId, P1.id())).orElseThrow();
            ReflectionTestUtils.setField(me, "money", 100_000L);
            var other = players.findById(new WorldPlayerKey(worldId, P2.id())).orElseThrow();
            ReflectionTestUtils.setField(other, "money", 100_000L);
        });
    }

    @Test
    void foundingNeedsLevelTwentyAndPutsTheHeadquartersWhereThePlayerIs() throws Exception {
        command(P2, UUID.randomUUID(), "", Map.of("name", "Partido do Sertão"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("LEVEL_REQUIRED")));
        command(P1, UUID.randomUUID(), "", Map.of("name", "PS"))
                .andExpect(status().isBadRequest());

        UUID found = UUID.randomUUID();
        command(P1, found, "", Map.of("name", "Partido do Sertão"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.party.name", equalTo("Partido do Sertão")))
                .andExpect(jsonPath("$.party.hqProvinceId", equalTo("pi-teresina")))
                .andExpect(jsonPath("$.party.hqProvinceName", equalTo("Teresina")))
                .andExpect(jsonPath("$.party.countryId", equalTo("PI")))
                .andExpect(jsonPath("$.party.openAccess", equalTo(true)))
                .andExpect(jsonPath("$.party.members[0].role", equalTo("LIDER")));
        // Reenvio não funda outro.
        command(P1, found, "", Map.of("name", "Partido do Sertão"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", equalTo("DUPLICATE")));
        command(P1, UUID.randomUUID(), "", Map.of("name", "Outro Partido"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("ALREADY_IN_PARTY")));

        setLevel(P2, 20);
        command(P2, UUID.randomUUID(), "", Map.of("name", "  partido do SERTÃO "))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("PARTY_NAME_TAKEN")));

        mockMvc.perform(get("/api/v1/worlds/{w}/parties", worldId).param("country", "PI"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].members", equalTo(1)))
                .andExpect(jsonPath("$[0].leaderName", equalTo("Jogador 1")));
        mockMvc.perform(get("/api/v1/worlds/{w}/parties", worldId).param("country", "CE"))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void closedPartiesTakeRequestsAndOnlyStaffAnswersThem() throws Exception {
        String party = found();
        command(P1, UUID.randomUUID(), "/" + party + "/settings",
                Map.of("openAccess", false, "acronym", "PDS", "ideology", "POPULISMO"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.party.acronym", equalTo("PDS")));
        command(P1, UUID.randomUUID(), "/" + party + "/settings", Map.of("openAccess", false, "acronym", "pds"))
                .andExpect(status().isBadRequest());

        command(P2, UUID.randomUUID(), "/" + party + "/join", Map.of())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.party.members", hasSize(1)))
                .andExpect(jsonPath("$.party.requests[0].accountId", equalTo(P2.id())))
                .andExpect(jsonPath("$.player.partyRequestId", equalTo(party)))
                .andExpect(jsonPath("$.player.party", nullValue()));
        command(P2, UUID.randomUUID(), "/" + party + "/join", Map.of())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("PARTY_REQUEST_PENDING")));
        command(P3, UUID.randomUUID(), "/" + party + "/join", Map.of()).andExpect(status().isCreated());

        // Quem não é do partido não responde pedidos.
        command(P3, UUID.randomUUID(), "/" + party + "/requests", Map.of("accountId", P2.id(), "approve", true))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_IN_PARTY")));
        command(P1, UUID.randomUUID(), "/" + party + "/requests", Map.of("accountId", P2.id(), "approve", true))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.party.members", hasSize(2)));
        // Membro sem cargo não responde.
        command(P2, UUID.randomUUID(), "/" + party + "/requests", Map.of("accountId", P3.id(), "approve", true))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code", equalTo("PARTY_ROLE_REQUIRED")));
        // Secretário responde.
        command(P1, UUID.randomUUID(), "/" + party + "/roles", Map.of("accountId", P2.id(), "role", "SECRETARIO"))
                .andExpect(status().isCreated());
        command(P2, UUID.randomUUID(), "/" + party + "/requests", Map.of("accountId", P3.id(), "approve", false))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.party.requests", hasSize(0)))
                .andExpect(jsonPath("$.party.members", hasSize(2)));
        command(P2, UUID.randomUUID(), "/" + party + "/requests", Map.of("accountId", P3.id(), "approve", true))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NO_PARTY_REQUEST")));
    }

    @Test
    void rolesHaveSeatsAndTheLeaderCannotLeave() throws Exception {
        String party = found();
        command(P2, UUID.randomUUID(), "/" + party + "/join", Map.of()).andExpect(status().isCreated());
        command(P3, UUID.randomUUID(), "/" + party + "/join", Map.of()).andExpect(status().isCreated());

        command(P2, UUID.randomUUID(), "/" + party + "/roles", Map.of("accountId", P3.id(), "role", "VICE"))
                .andExpect(status().isForbidden());
        command(P1, UUID.randomUUID(), "/" + party + "/roles", Map.of("accountId", P2.id(), "role", "VICE"))
                .andExpect(status().isCreated());
        command(P1, UUID.randomUUID(), "/" + party + "/roles", Map.of("accountId", P3.id(), "role", "VICE"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("PARTY_ROLE_FULL")));
        command(P1, UUID.randomUUID(), "/" + party + "/roles", Map.of("accountId", P2.id(), "role", "PORTA_VOZ"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("PARTY_ROLE_TAKEN")));
        command(P1, UUID.randomUUID(), "/" + party + "/roles", Map.of("accountId", P3.id(), "role", "LIDER"))
                .andExpect(status().isBadRequest());

        // O vice expulsa só quem não tem cargo; ninguém expulsa o líder.
        command(P2, UUID.randomUUID(), "/" + party + "/kick", Map.of("accountId", P1.id()))
                .andExpect(status().isForbidden());
        command(P2, UUID.randomUUID(), "/" + party + "/kick", Map.of("accountId", P3.id()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.party.members", hasSize(2)));

        // O vice renuncia; o líder não sai sem passar a liderança.
        command(P2, UUID.randomUUID(), "/" + party + "/roles", Map.of("accountId", P2.id(), "role", "MEMBRO"))
                .andExpect(status().isCreated());
        command(P1, UUID.randomUUID(), "/" + party + "/leave", Map.of())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("LEADER_CANNOT_LEAVE")));
        command(P1, UUID.randomUUID(), "/" + party + "/leader", Map.of("accountId", P2.id()))
                .andExpect(status().isCreated());
        JsonNode left = body(command(P1, UUID.randomUUID(), "/" + party + "/leave", Map.of())
                .andExpect(status().isCreated()));
        org.assertj.core.api.Assertions.assertThat(left.at("/party/members")).hasSize(1);
        org.assertj.core.api.Assertions.assertThat(left.at("/party/members/0/role").asText()).isEqualTo("LIDER");
        org.assertj.core.api.Assertions.assertThat(left.at("/party/members/0/accountId").asText())
                .isEqualTo(P2.id());
    }

    @Test
    void theTreasuryKeepsALedgerAndIsSharedOnDissolution() throws Exception {
        String party = found();
        command(P2, UUID.randomUUID(), "/" + party + "/join", Map.of()).andExpect(status().isCreated());

        command(P2, UUID.randomUUID(), "/" + party + "/donate", Map.of("amount", 999))
                .andExpect(status().isBadRequest());
        UUID donation = UUID.randomUUID();
        command(P2, donation, "/" + party + "/donate", Map.of("amount", 10_001))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.party.treasury", equalTo(10_001)))
                .andExpect(jsonPath("$.party.ledger[0].kind", equalTo("DOACAO")))
                .andExpect(jsonPath("$.player.money", equalTo(89_999)));
        command(P2, donation, "/" + party + "/donate", Map.of("amount", 10_001))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.party.treasury", equalTo(10_001)));
        command(P2, UUID.randomUUID(), "/" + party + "/withdraw", Map.of("amount", 1))
                .andExpect(status().isForbidden());

        // Quem não é membro não vê o livro-caixa.
        mockMvc.perform(get("/api/v1/worlds/{w}/parties/{p}", worldId, party).header("Authorization",
                        TOKENS.get(P3.id())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ledger", hasSize(0)));

        // O 3 entra depois; na dissolução, só quem tem 3 dias de partido divide o caixa.
        clock.advance(Duration.ofDays(1));
        command(P3, UUID.randomUUID(), "/" + party + "/join", Map.of()).andExpect(status().isCreated());
        clock.advance(Duration.ofDays(2));
        command(P1, UUID.randomUUID(), "/" + party + "/dissolve", Map.of())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.party.dissolvedAt").exists())
                .andExpect(jsonPath("$.party.members", hasSize(0)))
                .andExpect(jsonPath("$.player.money", equalTo(105_000)));
        transactions.executeWithoutResult(status -> {
            org.assertj.core.api.Assertions.assertThat(
                    players.findById(new WorldPlayerKey(worldId, P2.id())).orElseThrow().getMoney())
                    .isEqualTo(94_999);
            org.assertj.core.api.Assertions.assertThat(
                    players.findById(new WorldPlayerKey(worldId, P3.id())).orElseThrow().getPartyId()).isNull();
        });
        command(P2, UUID.randomUUID(), "/" + party + "/join", Map.of())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("PARTY_DISSOLVED")));
        // O nome fica livre de novo.
        command(P1, UUID.randomUUID(), "", Map.of("name", "Partido do Sertão")).andExpect(status().isCreated());
    }

    private String found() throws Exception {
        JsonNode founded = body(command(P1, UUID.randomUUID(), "", Map.of("name", "Partido do Sertão"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.player.party.role", equalTo("LIDER"))));
        assertThat(founded.at("/player/party/id").asText()).isEqualTo(founded.at("/party/id").asText());
        return founded.at("/party/id").asText();
    }

    private void setLevel(Player player, int level) {
        transactions.executeWithoutResult(status -> {
            var me = players.findById(new WorldPlayerKey(worldId, player.id())).orElseThrow();
            ReflectionTestUtils.setField(me, "level", level);
        });
    }

    private JsonNode body(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private ResultActions command(Player player, UUID commandId, String path, Map<String, Object> body)
            throws Exception {
        Map<String, Object> payload = new HashMap<>(body);
        payload.put("commandId", commandId.toString());
        return mockMvc.perform(post("/api/v1/worlds/" + worldId + "/parties" + path)
                .header("Authorization", TOKENS.get(player.id()))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)));
    }
}
