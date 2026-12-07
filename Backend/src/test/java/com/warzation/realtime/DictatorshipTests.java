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
 * Ditadura (Docs/01, seção 8.1, parte 6c da Etapa A2): declaração com 80%,
 * parlamento dissolvido, eleições suspensas, leis do ditador na hora e a
 * declaração de república que reabre a eleição.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:dictatorship;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class DictatorshipTests {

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
    private String partyA;
    private String partyB;

    /**
     * Jogador 1 lidera o Partido A, com o Jogador 3 de membro; o Jogador 2
     * lidera o Partido B. A primeira eleição faz do Jogador 1 o chefe de
     * Estado; A fica com a maior bancada.
     */
    @BeforeEach
    void electAGovernment() throws Exception {
        clock.set(ClockTestSupport.T0);
        for (Player player : List.of(P1, P2, P3)) {
            String previous = worldService.account(player).activeWorldId();
            if (previous != null) {
                worldService.leave(player, UUID.randomUUID(), previous);
            }
        }
        worldId = worldService.create(P1, UUID.randomUUID(), "nordeste-teste", "Mundo do ditador").world().id();
        for (Player player : List.of(P1, P2, P3)) {
            worldService.join(player, UUID.randomUUID(), worldId, "PI");
        }
        setLevel(P1, 20);
        setLevel(P2, 20);
        setLevel(P3, 15);
        partyA = found(P1, "Partido A");
        partyB = found(P2, "Partido B");
        command(P3, UUID.randomUUID(), "/parties/" + partyA + "/join", Map.of()).andExpect(status().isCreated());

        clock.advance(Duration.ofHours(24));
        vote(P1, "PRESIDENCIAL", partyA);
        vote(P1, "PARLAMENTAR", partyA);
        vote(P3, "PRESIDENCIAL", partyA);
        vote(P3, "PARLAMENTAR", partyA);
        vote(P2, "PRESIDENCIAL", partyB);
        vote(P2, "PARLAMENTAR", partyB);
        clock.advance(Duration.ofHours(24));
        politics(P1).andExpect(jsonPath("$.head.accountId", equalTo(P1.id())))
                .andExpect(jsonPath("$.primeMinister", nullValue()));
    }

    @Test
    void theHeadDeclaresADictatorshipRulesAloneAndLaterDeclaresTheRepublic() throws Exception {
        propose(P1, declaration("DECLARACAO_DE_DITADURA")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("COUNTRY_TOO_YOUNG")));
        clock.advance(Duration.ofDays(13));
        propose(P2, declaration("DECLARACAO_DE_DITADURA")).andExpect(status().isForbidden());
        String declaration = open(propose(P1, declaration("DECLARACAO_DE_DITADURA")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.bills.open[0].majority", equalTo("ABSOLUTA_80"))));
        String other = open(propose(P2, Map.of("kind", "LEI_GENERICA", "title", "Outra", "description", "Texto"))
                .andExpect(status().isCreated()));
        voteBill(P1, declaration, true).andExpect(status().isCreated());
        voteBill(P2, declaration, true).andExpect(status().isCreated());
        clock.advance(Duration.ofHours(24));

        // Parlamento dissolvido, outras leis rejeitadas, sem eleição.
        politics(P1).andExpect(jsonPath("$.governmentForm", equalTo("DITADURA")))
                .andExpect(jsonPath("$.head.accountId", equalTo(P1.id())))
                .andExpect(jsonPath("$.election", nullValue()))
                .andExpect(jsonPath("$.parliament.seats", equalTo(0)));
        bills(P1).andExpect(jsonPath("$.recent[?(@.id == '" + other + "')].status", equalTo(List.of("REJEITADO"))))
                .andExpect(jsonPath("$.recent[?(@.id == '" + declaration + "')].status",
                        equalTo(List.of("APROVADO"))));
        bills(P2).andExpect(jsonPath("$.legislator", equalTo(false)));

        // Só o ditador propõe, e a lei dele passa na hora; o Ministro da Economia decide imposto.
        command(P1, UUID.randomUUID(), "/countries/PI/cabinet/ECONOMIA", Map.of("accountId", P2.id()))
                .andExpect(status().isCreated());
        propose(P2, Map.of("kind", "LEI_GENERICA", "title", "Lei", "description", "Texto"))
                .andExpect(status().isForbidden());
        String tax = open(propose(P2, Map.of("kind", "IMPOSTO", "title", "Imposto", "description", "Texto",
                "resource", "OURO", "percent", 7)).andExpect(status().isCreated()));
        voteBill(P2, tax, true).andExpect(status().isCreated());
        politics(P1).andExpect(jsonPath("$.taxes.OURO", equalTo(7)));
        String decree = open(propose(P1, Map.of("kind", "TAMANHO_PARLAMENTO", "title", "Cem", "description", "Texto",
                "size", 100)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.bills.open", hasSize(0))));
        bills(P1).andExpect(jsonPath("$.recent[?(@.id == '" + decree + "')].status", equalTo(List.of("APROVADO"))));
        politics(P1).andExpect(jsonPath("$.parliamentSize", equalTo(100)));

        // A república só depois da trava de 7 dias; aí a eleição abre na hora.
        propose(P1, declaration("DECLARACAO_DE_REPUBLICA")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("FORM_LOCKED")));
        clock.advance(Duration.ofDays(7));
        politics(P1).andExpect(jsonPath("$.election", nullValue()));
        propose(P2, declaration("DECLARACAO_DE_REPUBLICA")).andExpect(status().isForbidden());
        propose(P1, declaration("DECLARACAO_DE_REPUBLICA")).andExpect(status().isCreated());
        politics(P1).andExpect(jsonPath("$.governmentForm", equalTo("REPUBLICA")))
                .andExpect(jsonPath("$.head.accountId", equalTo(P1.id())))
                .andExpect(jsonPath("$.election.phase", equalTo("CANDIDATURA")))
                .andExpect(jsonPath("$.election.seats", equalTo(100)))
                .andExpect(jsonPath("$.cabinet.ECONOMIA.accountId", equalTo(P2.id())));
    }

    private static Map<String, Object> declaration(String kind) {
        return Map.of("kind", kind, "title", "Declaração", "description", "Texto");
    }

    // ------------------------------------------------------------- auxiliares

    private String open(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).at("/billId").asText();
    }

    private void ageAccount(Player player) {
        // created_at não é atualizável pela entidade.
        jdbc.update("UPDATE accounts SET created_at = ? WHERE id = ?", clock.offsetNow().minusDays(30), player.id());
    }

    private ResultActions politics(Player viewer) throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/{w}/countries/PI/politics", worldId)
                .header("Authorization", TOKENS.get(viewer.id())));
    }

    private ResultActions bills(Player viewer) throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/{w}/countries/PI/bills", worldId)
                .header("Authorization", TOKENS.get(viewer.id())));
    }

    private String found(Player player, String name) throws Exception {
        return objectMapper.readTree(command(player, UUID.randomUUID(), "/parties", Map.of("name", name))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString())
                .at("/party/id").asText();
    }

    private void vote(Player player, String kind, String partyId) throws Exception {
        command(player, UUID.randomUUID(), "/countries/PI/vote", Map.of("kind", kind, "partyId", partyId))
                .andExpect(status().isCreated());
    }

    private void setLevel(Player player, int level) {
        transactions.executeWithoutResult(status -> ReflectionTestUtils.setField(
                players.findById(new WorldPlayerKey(worldId, player.id())).orElseThrow(), "level", level));
    }

    private ResultActions propose(Player player, Map<String, Object> body) throws Exception {
        return command(player, UUID.randomUUID(), "/countries/PI/bills", body);
    }

    private ResultActions voteBill(Player player, String billId, boolean approve) throws Exception {
        return command(player, UUID.randomUUID(), "/countries/PI/bills/" + billId + "/vote",
                Map.of("approve", approve));
    }

    private ResultActions veto(Player player, String billId) throws Exception {
        return command(player, UUID.randomUUID(), "/countries/PI/bills/" + billId + "/veto", Map.of());
    }

    private ResultActions returnBill(Player player, String billId) throws Exception {
        return command(player, UUID.randomUUID(), "/countries/PI/bills/" + billId + "/return", Map.of());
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
