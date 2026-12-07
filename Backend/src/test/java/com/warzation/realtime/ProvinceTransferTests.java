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
 * Transferência de província por lei (Docs/01, seção 8.7, parte 6d da Etapa
 * A2): a lei no país que entrega, a aprovação de 1 hora com o voto do chefe
 * do governo no que recebe e a troca de dono.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:transfer;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class ProvinceTransferTests {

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
    private ProvinceGovernorRepository governors;

    @Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Autowired
    private TransactionTemplate transactions;

    @Autowired
    private MutableClock clock;


    private String worldId;

    /** Jogadores 1 e 2 no Piauí, com o 1 de chefe de Estado; o Jogador 3 chefia o Ceará. */
    @BeforeEach
    void twoGovernments() {
        clock.set(ClockTestSupport.T0);
        for (Player player : List.of(P1, P2, P3)) {
            String previous = worldService.account(player).activeWorldId();
            if (previous != null) {
                worldService.leave(player, UUID.randomUUID(), previous);
            }
        }
        worldId = worldService.create(P1, UUID.randomUUID(), "nordeste-teste", "Mundo da fronteira").world().id();
        worldService.join(P1, UUID.randomUUID(), worldId, "PI");
        worldService.join(P2, UUID.randomUUID(), worldId, "PI");
        worldService.join(P3, UUID.randomUUID(), worldId, "CE");
        transactions.executeWithoutResult(status -> {
            countries.findById(new WorldKey(worldId, "PI")).orElseThrow().setHead(P1.id());
            countries.findById(new WorldKey(worldId, "CE")).orElseThrow().setHead(P3.id());
            governors.save(new ProvinceGovernor(worldId, "pi-parnaiba", P2.id(), clock.offsetNow()));
        });
    }

    @Test
    void theGiverPassesTheLawAndTheReceiverApprovesWithItsHeadsVote() throws Exception {
        bills(P1, "PI").andExpect(jsonPath("$.transfer.provinces[*].id",
                        equalTo(List.of("pi-floriano", "pi-parnaiba"))))
                .andExpect(jsonPath("$.transfer.countries", hasSize(8)));
        propose(P1, transfer("pi-teresina", "CE")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.provinceId", equalTo("a capital não se transfere")));
        propose(P1, transfer("pi-parnaiba", "PI")).andExpect(status().isBadRequest());
        propose(P1, Map.of("kind", "APROVACAO_DE_TRANSFERENCIA", "title", "T", "description", "T"))
                .andExpect(status().isBadRequest());

        // Sem o voto do chefe do Ceará, a aprovação cai.
        String law = open(propose(P1, transfer("pi-parnaiba", "CE")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.bills.open[0].subject", equalTo("Parnaíba para Ceará")))
                .andExpect(jsonPath("$.bills.open[0].majority", equalTo("ABSOLUTA"))));
        voteBill(P1, "PI", law, true).andExpect(status().isCreated());
        clock.advance(Duration.ofHours(24));
        bills(P1, "PI").andExpect(jsonPath("$.recent[?(@.id == '" + law + "')].status", equalTo(List.of("APROVADO"))));
        bills(P3, "CE").andExpect(jsonPath("$.open[0].kind", equalTo("APROVACAO_DE_TRANSFERENCIA")))
                .andExpect(jsonPath("$.open[0].subject", equalTo("Parnaíba de Piauí")))
                .andExpect(jsonPath("$.open[0].endsAt", equalTo("2026-11-17T13:00:00Z")));
        clock.advance(Duration.ofHours(1));
        bills(P3, "CE").andExpect(jsonPath("$.open", hasSize(0)))
                .andExpect(jsonPath("$.recent[0].status", equalTo("REJEITADO")));
        assertThat(owner("pi-parnaiba")).isEqualTo("PI");

        // De novo, agora com o voto dele: a província muda de dono e o governador sai.
        law = open(propose(P1, transfer("pi-parnaiba", "CE")).andExpect(status().isCreated()));
        voteBill(P1, "PI", law, true).andExpect(status().isCreated());
        clock.advance(Duration.ofHours(24));
        String approval = objectMapper.readTree(bills(P3, "CE").andReturn().getResponse().getContentAsString())
                .at("/open/0/id").asText();
        propose(P1, transfer("pi-parnaiba", "MA")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.provinceId",
                        equalTo("já há uma transferência desta província em andamento")));
        voteBill(P3, "CE", approval, true).andExpect(status().isCreated());
        clock.advance(Duration.ofHours(1));
        bills(P3, "CE").andExpect(jsonPath("$.recent[0].status", equalTo("APROVADO")));
        assertThat(owner("pi-parnaiba")).isEqualTo("CE");
        assertThat(governors.findById(new ProvinceGovernor.Key(worldId, "pi-parnaiba"))).isEmpty();

        // Com uma província só além da capital, o Piauí ainda entrega Floriano; depois, nada.
        bills(P1, "PI").andExpect(jsonPath("$.transfer.provinces[*].id", equalTo(List.of("pi-floriano"))));
    }

    private static Map<String, Object> transfer(String provinceId, String countryId) {
        return Map.of("kind", "TRANSFERENCIA_DE_PROVINCIA", "title", "Fronteira", "description", "Texto",
                "provinceId", provinceId, "countryId", countryId);
    }

    private String owner(String provinceId) {
        return provinces.findById(new WorldKey(worldId, provinceId)).orElseThrow().getCountryId();
    }

    private ResultActions bills(Player viewer, String countryId) throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/{w}/countries/{c}/bills", worldId, countryId)
                .header("Authorization", TOKENS.get(viewer.id())));
    }

    private ResultActions voteBill(Player player, String countryId, String billId, boolean approve)
            throws Exception {
        return command(player, UUID.randomUUID(), "/countries/" + countryId + "/bills/" + billId + "/vote",
                Map.of("approve", approve));
    }

    // ------------------------------------------------------------- auxiliares

    private String open(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).at("/billId").asText();
    }

    private ResultActions propose(Player player, Map<String, Object> body) throws Exception {
        return command(player, UUID.randomUUID(), "/countries/PI/bills", body);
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
