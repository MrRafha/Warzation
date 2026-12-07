package com.warzation.realtime;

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
 * Parlamentarismo (Docs/01, seção 8.1, parte 6a da Etapa A2): a lei Forma de
 * governo, o primeiro-ministro, o presidente simbólico, a devolução de lei e a
 * moção de censura.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:forms;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class GovernmentFormTests {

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
    private CabinetMemberRepository cabinet;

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
        worldId = worldService.create(P1, UUID.randomUUID(), "nordeste-teste", "Mundo das formas").world().id();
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
    void theRepublicTurnsParliamentaryAndThePrimeMinisterGovernsWhileThePresidentReturnsBills() throws Exception {
        propose(P1, form("MONARQUIA_CONSTITUCIONAL")).andExpect(status().isBadRequest());
        propose(P1, form("REPUBLICA")).andExpect(status().isBadRequest());
        propose(P1, censure(P2)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_PARLIAMENTARY")));

        String formBill = open(propose(P1, form("REPUBLICA_PARLAMENTARISTA")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.bills.open[0].majority", equalTo("ABSOLUTA")))
                .andExpect(jsonPath("$.bills.open[0].vetoable", equalTo(false)))
                .andExpect(jsonPath("$.bills.open[0].returnable", equalTo(false))));
        voteBill(P1, formBill, true).andExpect(status().isCreated());
        voteBill(P2, formBill, true).andExpect(status().isCreated());
        clock.advance(Duration.ofHours(24));

        // O líder do maior partido é o presidente; quem governa é o próximo do partido.
        politics(P1).andExpect(jsonPath("$.governmentForm", equalTo("REPUBLICA_PARLAMENTARISTA")))
                .andExpect(jsonPath("$.head.accountId", equalTo(P1.id())))
                .andExpect(jsonPath("$.primeMinister.accountId", equalTo(P3.id())))
                .andExpect(jsonPath("$.formLockedUntil", notNullValue()));
        // O presidente não é deputado nem vota; pode devolver projetos.
        bills(P1).andExpect(jsonPath("$.legislator", equalTo(false)))
                .andExpect(jsonPath("$.canVeto", equalTo(false)))
                .andExpect(jsonPath("$.canReturn", equalTo(true)));
        bills(P3).andExpect(jsonPath("$.legislator", equalTo(true)))
                .andExpect(jsonPath("$.canReturn", equalTo(false)));
        propose(P3, form("REPUBLICA")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("FORM_LOCKED")));

        // O presidente nomeia só o Ministro do Interior; o primeiro-ministro, os demais.
        command(P3, UUID.randomUUID(), "/countries/PI/cabinet/INTERIOR", Map.of("accountId", P2.id()))
                .andExpect(status().isForbidden());
        command(P1, UUID.randomUUID(), "/countries/PI/cabinet/DEFESA", Map.of("accountId", P2.id()))
                .andExpect(status().isForbidden());
        command(P1, UUID.randomUUID(), "/countries/PI/cabinet/INTERIOR", Map.of("accountId", P2.id()))
                .andExpect(status().isCreated());

        // Devolução: os votos zeram e a votação recomeça; uma vez só.
        String taxBill = open(propose(P2, Map.of("kind", "IMPOSTO", "title", "Imposto", "description", "Texto",
                "resource", "DIAMANTE", "percent", 10)).andExpect(status().isCreated()));
        voteBill(P2, taxBill, true).andExpect(status().isCreated());
        veto(P1, taxBill).andExpect(status().isForbidden());
        clock.advance(Duration.ofHours(12));
        returnBill(P3, taxBill).andExpect(status().isForbidden());
        returnBill(P1, taxBill).andExpect(status().isCreated())
                .andExpect(jsonPath("$.bills.open[0].returnedAt", notNullValue()))
                .andExpect(jsonPath("$.bills.open[0].yes", equalTo(0)));
        returnBill(P1, taxBill).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_RETURNABLE")));
        voteBill(P2, taxBill, true).andExpect(status().isCreated());
        voteBill(P3, taxBill, true).andExpect(status().isCreated());
        clock.advance(Duration.ofHours(12));
        politics(P1).andExpect(jsonPath("$.taxes.DIAMANTE", equalTo(0)));
        clock.advance(Duration.ofHours(12));
        politics(P1).andExpect(jsonPath("$.taxes.DIAMANTE", equalTo(10)));

        // Moção de censura: o nome proposto precisa poder assumir.
        propose(P2, censure(P3)).andExpect(status().isBadRequest());
        propose(P2, censure(P1)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.accountId", equalTo("o chefe de Estado não pode")));
        propose(P2, censure(P2)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.accountId", equalTo("a conta precisa ter 14 dias ou mais")));
        ageAccount(P2);
        String censureBill = open(propose(P2, censure(P2)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.bills.open[0].majority", equalTo("ABSOLUTA"))));
        voteBill(P2, censureBill, true).andExpect(status().isCreated());
        voteBill(P3, censureBill, true).andExpect(status().isCreated());
        clock.advance(Duration.ofHours(24));
        // O novo primeiro-ministro deixa o ministério; o resto do gabinete fica.
        politics(P1).andExpect(jsonPath("$.primeMinister.accountId", equalTo(P2.id())))
                .andExpect(jsonPath("$.cabinet.INTERIOR").doesNotExist());
        bills(P3).andExpect(jsonPath("$.legislator", equalTo(false)));
    }

    @Test
    void inParliamentarismTheElectionPicksASymbolicPresidentAndThePrimeMinisterFromTheParliament() throws Exception {
        transactions.executeWithoutResult(status -> {
            countries.findById(new WorldKey(worldId, "PI")).orElseThrow()
                    .changeForm(GovernmentForm.REPUBLICA_PARLAMENTARISTA, clock.offsetNow());
            cabinet.save(new CabinetMember(worldId, "PI", CabinetRole.ECONOMIA, P2.id(), clock.offsetNow()));
        });

        // Candidaturas da próxima eleição: o líder não concorre a presidente.
        clock.advance(Duration.ofDays(7));
        politics(P1).andExpect(jsonPath("$.election.phase", equalTo("VOTACAO")))
                .andExpect(jsonPath("$.election.presidential", hasSize(2)))
                .andExpect(jsonPath("$.election.presidential[?(@.partyId == '" + partyA + "')].candidate.accountId",
                        equalTo(List.of(P3.id()))))
                .andExpect(jsonPath("$.election.presidential[?(@.partyId == '" + partyB + "')].candidate",
                        equalTo(java.util.Collections.singletonList(null))));
        vote(P1, "PRESIDENCIAL", partyA);
        vote(P1, "PARLAMENTAR", partyA);
        vote(P3, "PARLAMENTAR", partyA);
        vote(P2, "PARLAMENTAR", partyB);
        clock.advance(Duration.ofHours(24));

        politics(P1).andExpect(jsonPath("$.head.accountId", equalTo(P3.id())))
                .andExpect(jsonPath("$.primeMinister.accountId", equalTo(P1.id())))
                .andExpect(jsonPath("$.cabinet.ECONOMIA.accountId", equalTo(P2.id())));
    }

    // ------------------------------------------------------------- auxiliares

    private static Map<String, Object> form(String form) {
        return Map.of("kind", "FORMA_DE_GOVERNO", "title", "Forma", "description", "Texto", "form", form);
    }

    private static Map<String, Object> censure(Player next) {
        return Map.of("kind", "MOCAO_DE_CENSURA", "title", "Censura", "description", "Texto",
                "accountId", next.id());
    }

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
