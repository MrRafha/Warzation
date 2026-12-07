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
import com.warzation.domain.politics.Party;
import com.warzation.domain.politics.PartyRepository;
import com.warzation.domain.politics.PartyRole;
import com.warzation.domain.politics.ProvinceGovernor;
import com.warzation.domain.politics.ProvinceGovernorRepository;
import com.warzation.domain.world.WorldProvinceRepository;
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
 * Independência por lei e eleição de fundação (Docs/01, seção 8.7, parte 6d2
 * da Etapa A2): a província vira um país sem governo, a eleição abre 72 h
 * depois e o vencedor funda a república provisória.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:independence;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class IndependenceTests {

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
    private WorldProvinceRepository provinces;

    @Autowired
    private PartyRepository parties;

    @Autowired
    private ProvinceGovernorRepository governors;

    @Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Autowired
    private TransactionTemplate transactions;

    @Autowired
    private MutableClock clock;

    private String worldId;

    /**
     * Os três no Piauí, com o Jogador 1 de chefe de Estado em Teresina; o
     * Jogador 2 lidera um partido com sede em Parnaíba, onde está com o 3.
     */
    @BeforeEach
    void piaui() {
        clock.set(ClockTestSupport.T0);
        for (Player player : List.of(P1, P2, P3)) {
            String previous = worldService.account(player).activeWorldId();
            if (previous != null) {
                worldService.leave(player, UUID.randomUUID(), previous);
            }
        }
        worldId = worldService.create(P1, UUID.randomUUID(), "nordeste-teste", "Mundo livre").world().id();
        for (Player player : List.of(P1, P2, P3)) {
            worldService.join(player, UUID.randomUUID(), worldId, "PI");
        }
        transactions.executeWithoutResult(status -> {
            countries.findById(new WorldKey(worldId, "PI")).orElseThrow().setHead(P1.id());
            governors.save(new ProvinceGovernor(worldId, "pi-parnaiba", P3.id(), clock.offsetNow()));
            Party party = parties.save(new Party(UUID.randomUUID().toString(), worldId, "Frente Litorânea",
                    "pi-parnaiba", clock.offsetNow()));
            players.findById(new WorldPlayerKey(worldId, P2.id())).orElseThrow()
                    .joinParty(party.getId(), PartyRole.LIDER, clock.offsetNow());
        });
        jdbc.update("update world_players set location_province_id = 'pi-parnaiba' where world_id = ?"
                + " and account_id in ('jogador-2', 'jogador-3')", worldId);
    }

    @Test
    void theProvinceBecomesACountryAndTheFoundingElectionPicksItsHead() throws Exception {
        propose(independence("pi-teresina")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.provinceId", equalTo("a capital não fica independente")));
        String law = open(propose(independence("pi-parnaiba")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.bills.open[0].subject", equalTo("Parnaíba"))));
        propose(independence("pi-parnaiba")).andExpect(status().isBadRequest());
        voteBill(P1, law, true).andExpect(status().isCreated());
        clock.advance(Duration.ofHours(24));
        bills(P1).andExpect(jsonPath("$.recent[?(@.id == '" + law + "')].status", equalTo(List.of("APROVADO"))));

        String newCountry = owner("pi-parnaiba");
        assertThat(newCountry).isNotEqualTo("PI");
        var created = countries.findById(new WorldKey(worldId, newCountry)).orElseThrow();
        assertThat(created.getName()).isEqualTo("Parnaíba (Independente)");
        assertThat(created.getHeadAccountId()).isNull();
        assertThat(governors.findById(new ProvinceGovernor.Key(worldId, "pi-parnaiba"))).isEmpty();
        // Sem governo, ninguém entra no país ainda.
        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> worldService.join(P1, UUID.randomUUID(), worldId, newCountry))
                .isInstanceOf(com.warzation.application.InvalidCommandException.class);

        // A eleição abre 72 h depois do fim da votação da lei.
        founding(P3).andExpect(status().isOk())
                .andExpect(jsonPath("$.voting", equalTo(false)))
                .andExpect(jsonPath("$.votingStartsAt", equalTo("2026-11-20T12:00:00Z")))
                .andExpect(jsonPath("$.candidates[*].accountId", equalTo(List.of(P2.id()))));
        vote(P3, P2.id()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("FOUNDING_NOT_OPEN")));
        clock.advance(Duration.ofHours(72));
        founding(P3).andExpect(jsonPath("$.voting", equalTo(true))).andExpect(jsonPath("$.canVote", equalTo(true)));
        vote(P1, P2.id()).andExpect(status().isForbidden());
        vote(P3, P1.id()).andExpect(status().isBadRequest());
        vote(P3, P2.id()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.founding.myVote", equalTo(P2.id())))
                .andExpect(jsonPath("$.founding.candidates[0].votes", equalTo(1)));
        vote(P3, P2.id()).andExpect(status().isConflict());

        // Fim da votação: o líder funda a república e quem votou vira cidadão.
        clock.advance(Duration.ofHours(24));
        founding(P3).andExpect(status().isNotFound());
        var founded = countries.findById(new WorldKey(worldId, newCountry)).orElseThrow();
        assertThat(founded.getName()).isEqualTo("Parnaíba (Provisório)");
        assertThat(founded.getHeadAccountId()).isEqualTo(P2.id());
        assertThat(founded.getParliamentSize()).isEqualTo(20);
        assertThat(citizenship(P2)).isEqualTo(newCountry);
        assertThat(citizenship(P3)).isEqualTo(newCountry);
        assertThat(citizenship(P1)).isEqualTo("PI");
    }

    @Test
    void withoutVotesTheFoundingElectionWaitsThreeDays() throws Exception {
        String law = open(propose(independence("pi-floriano")).andExpect(status().isCreated()));
        voteBill(P1, law, true).andExpect(status().isCreated());
        clock.advance(Duration.ofHours(24));
        bills(P1).andExpect(status().isOk());
        clock.advance(Duration.ofHours(72 + 24));
        mockMvc.perform(get("/api/v1/worlds/{w}/provinces/pi-floriano/founding", worldId)
                        .header("Authorization", TOKENS.get(P1.id())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.voting", equalTo(false)))
                .andExpect(jsonPath("$.votingEndsAt", equalTo("2026-11-24T12:00:00Z")));
        assertThat(countries.findById(new WorldKey(worldId, owner("pi-floriano"))).orElseThrow().getHeadAccountId())
                .isNull();
    }

    private static Map<String, Object> independence(String provinceId) {
        return Map.of("kind", "INDEPENDENCIA_DE_PROVINCIA", "title", "Liberdade", "description", "Texto",
                "provinceId", provinceId);
    }

    private String owner(String provinceId) {
        return provinces.findById(new WorldKey(worldId, provinceId)).orElseThrow().getCountryId();
    }

    private String citizenship(Player player) {
        return players.findById(new WorldPlayerKey(worldId, player.id())).orElseThrow().getCitizenshipCountryId();
    }

    private ResultActions founding(Player viewer) throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/{w}/provinces/pi-parnaiba/founding", worldId)
                .header("Authorization", TOKENS.get(viewer.id())));
    }

    private ResultActions vote(Player player, String candidate) throws Exception {
        return command(player, "/provinces/pi-parnaiba/founding/vote", Map.of("candidateAccountId", candidate));
    }

    private ResultActions bills(Player viewer) throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/{w}/countries/PI/bills", worldId)
                .header("Authorization", TOKENS.get(viewer.id())));
    }

    private ResultActions voteBill(Player player, String billId, boolean approve) throws Exception {
        return command(player, "/countries/PI/bills/" + billId + "/vote", Map.of("approve", approve));
    }

    private String open(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).at("/billId").asText();
    }

    private ResultActions propose(Map<String, Object> body) throws Exception {
        return command(P1, "/countries/PI/bills", body);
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
