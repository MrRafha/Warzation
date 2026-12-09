package com.warzation.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.warzation.application.clock.ClockTestSupport;
import com.warzation.application.clock.ClockTestSupport.MutableClock;
import com.warzation.application.player.Player;
import com.warzation.application.world.WorldService;
import com.warzation.domain.world.Badge;
import com.warzation.domain.world.PlayerBadge;
import com.warzation.domain.world.PlayerBadgeRepository;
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
 * Projetos de lei (Docs/01, seção 8.5) e o portão da Etapa A2: uma eleição
 * completa forma governo e aprova uma lei de imposto, que passa a ser cobrada
 * no turno de trabalho.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:laws;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class LawTests {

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
    private TransactionTemplate transactions;

    @Autowired
    private MutableClock clock;

    @Autowired
    private PlayerBadgeRepository badges;

    private String worldId;
    private String partyA;
    private String partyB;

    /** Eleição completa: Jogador 1 vira chefe de Estado; Jogadores 1 e 2 viram deputados. */
    @BeforeEach
    void electAGovernment() throws Exception {
        clock.set(ClockTestSupport.T0);
        for (Player player : List.of(P1, P2, P3)) {
            String previous = worldService.account(player).activeWorldId();
            if (previous != null) {
                worldService.leave(player, UUID.randomUUID(), previous);
            }
        }
        worldId = worldService.create(P1, UUID.randomUUID(), "nordeste-teste", "Mundo das leis").world().id();
        for (Player player : List.of(P1, P2, P3)) {
            worldService.join(player, UUID.randomUUID(), worldId, "PI");
        }
        setLevel(P1, 20);
        setLevel(P2, 20);
        setLevel(P3, 15);
        partyA = found(P1, "Partido A");
        partyB = found(P2, "Partido B");

        clock.advance(Duration.ofHours(24));
        vote(P1, "PRESIDENCIAL", partyA);
        vote(P1, "PARLAMENTAR", partyA);
        vote(P3, "PRESIDENCIAL", partyA);
        vote(P3, "PARLAMENTAR", partyA);
        vote(P2, "PRESIDENCIAL", partyB);
        vote(P2, "PARLAMENTAR", partyB);
        clock.advance(Duration.ofHours(24));
        mockMvc.perform(get("/api/v1/worlds/{w}/countries/PI/politics", worldId)
                        .header("Authorization", TOKENS.get(P1.id())))
                .andExpect(jsonPath("$.head.accountId", equalTo(P1.id())))
                .andExpect(jsonPath("$.taxes.DIAMANTE", equalTo(0)));
    }

    @Test
    void theElectedParliamentPassesATaxLawThatTheTurnThenCharges() throws Exception {
        bills(P3).andExpect(jsonPath("$.legislator", equalTo(false)));
        propose(P3, UUID.randomUUID(), tax("DIAMANTE", 10))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code", equalTo("NOT_A_LEGISLATOR")));
        propose(P2, UUID.randomUUID(), tax("DIAMANTE", 101)).andExpect(status().isBadRequest());

        UUID taxBill = UUID.randomUUID();
        propose(P2, taxBill, tax("DIAMANTE", 10))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.billId", equalTo(taxBill.toString())))
                .andExpect(jsonPath("$.bills.open[0].params", equalTo("DIAMANTE:10")))
                .andExpect(jsonPath("$.bills.open[0].majority", equalTo("SIMPLES")));
        propose(P2, taxBill, tax("DIAMANTE", 10))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", equalTo("DUPLICATE")))
                .andExpect(jsonPath("$.bills.open", hasSize(1)));
        propose(P2, UUID.randomUUID(), Map.of("kind", "LEI_GENERICA", "title", "Outra", "description", "Texto"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("BILL_LIMIT")));
        propose(P1, UUID.randomUUID(), tax("OURO", 5))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("BILL_TOPIC_OPEN")));

        String bill = taxBill.toString();
        voteBill(P3, bill, true).andExpect(status().isForbidden());
        voteBill(P1, bill, true).andExpect(status().isCreated());
        voteBill(P1, bill, false)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("ALREADY_VOTED")));
        voteBill(P2, bill, true)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bills.open[0].yes", equalTo(2)))
                .andExpect(jsonPath("$.bills.open[0].yesVoters[*].name", contains("Jogador 1", "Jogador 2")));

        // A lei só vale no fim da votação.
        clock.advance(Duration.ofHours(23));
        bills(P1).andExpect(jsonPath("$.open", hasSize(1)));
        clock.advance(Duration.ofHours(1));
        bills(P1)
                .andExpect(jsonPath("$.open", hasSize(0)))
                .andExpect(jsonPath("$.recent[0].status", equalTo("APROVADO")))
                .andExpect(jsonPath("$.recent[0].eligible", equalTo(2)));
        mockMvc.perform(get("/api/v1/worlds/{w}/countries/PI/politics", worldId)
                        .header("Authorization", TOKENS.get(P1.id())))
                .andExpect(jsonPath("$.taxes.DIAMANTE", equalTo(10)))
                .andExpect(jsonPath("$.taxes.OURO", equalTo(0)));

        // O turno paga o imposto ao tesouro do país. Jogador 3 (nível 15, Cientista 1) em Teresina (região 10%):
        // base 1.293 + nível 135 + Cientista 3 = 1.431; região 129 + 13 + 0 = 142; bruto 1.573;
        // imposto 10% = 157; líquido 1.416.
        transactions.executeWithoutResult(status -> ReflectionTestUtils.setField(
                players.findById(new WorldPlayerKey(worldId, P1.id())).orElseThrow(), "money", 20_000L));
        String factoryId = objectMapper.readTree(command(P1, UUID.randomUUID(), "/factories",
                        Map.of("type", "DIAMANTE", "wageMode", "PERCENT", "wageValue", 100, "name", "Fábrica do teste"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString())
                .at("/factory/id").asText();
        command(P3, UUID.randomUUID(), "/factories/" + factoryId + "/job", Map.of()).andExpect(status().isCreated());
        command(P3, UUID.randomUUID(), "/me/work", Map.of())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.work.produced", equalTo(1_416)));
        transactions.executeWithoutResult(status -> assertThat(
                countries.findById(new WorldKey(worldId, "PI")).orElseThrow().getTreasury()).isEqualTo(157));
    }

    @Test
    void theHeadOfStateVetoesAndTheProposerWithdraws() throws Exception {
        UUID generic = UUID.randomUUID();
        propose(P2, generic, Map.of("kind", "LEI_GENERICA", "title", "Feriado", "description", "Dia do sertão"))
                .andExpect(status().isCreated());
        veto(P2, generic.toString()).andExpect(status().isForbidden());
        veto(P1, generic.toString())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bills.recent[0].status", equalTo("VETADO")));
        voteBill(P1, generic.toString(), true)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("BILL_CLOSED")));

        // Nome do Estado não aceita veto; quem propôs pode retirar.
        UUID rename = UUID.randomUUID();
        propose(P1, rename, Map.of("kind", "NOME_DO_ESTADO", "title", "Novo nome", "description", "Mudança",
                "name", "República do Parnaíba"))
                .andExpect(status().isCreated());
        veto(P1, rename.toString())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_VETOABLE")));
        clock.advance(Duration.ofMinutes(1));
        command(P2, UUID.randomUUID(), "/countries/PI/bills/" + rename + "/withdraw", Map.of())
                .andExpect(status().isForbidden());
        command(P1, UUID.randomUUID(), "/countries/PI/bills/" + rename + "/withdraw", Map.of())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bills.recent[0].status", equalTo("RETIRADO")));

        // Sem votos, o projeto é rejeitado no fim do prazo.
        UUID size = UUID.randomUUID();
        propose(P1, size, Map.of("kind", "TAMANHO_PARLAMENTO", "title", "Mais cadeiras", "description", "100",
                "size", 100))
                .andExpect(status().isCreated());
        clock.advance(Duration.ofHours(24));
        bills(P1).andExpect(jsonPath("$.recent[0].status", equalTo("REJEITADO")));
    }

    @Test
    void theCabinetIsAppointedVotesAndTheEconomyMinisterDecidesTaxesAlone() throws Exception {
        // Só o chefe de Estado nomeia; o ministro precisa ser cidadão e ter um cargo só.
        command(P2, UUID.randomUUID(), "/countries/PI/cabinet/ECONOMIA", Map.of("accountId", P3.id()))
                .andExpect(status().isForbidden());
        UUID appoint = UUID.randomUUID();
        command(P1, appoint, "/countries/PI/cabinet/ECONOMIA", Map.of("accountId", P3.id()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.politics.cabinet.ECONOMIA.accountId", equalTo(P3.id())));
        // A nomeação dá a insígnia Membro do Gabinete a quem foi nomeado.
        assertThat(badges.findById(new PlayerBadge.Key(worldId, P3.id(), Badge.MEMBRO_DO_GABINETE))).isPresent();
        command(P1, appoint, "/countries/PI/cabinet/ECONOMIA", Map.of("accountId", P3.id()))
                .andExpect(status().isOk());
        command(P1, UUID.randomUUID(), "/countries/PI/cabinet/URBANISMO", Map.of("accountId", P3.id()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("CABINET_TAKEN")));
        command(P1, UUID.randomUUID(), "/countries/PI/cabinet/URBANISMO", Map.of("accountId", P1.id()))
                .andExpect(status().isConflict());

        // O ministro passa a propor e votar; o voto da Economia decide o imposto na hora.
        bills(P3).andExpect(jsonPath("$.legislator", equalTo(true)));
        UUID taxBill = UUID.randomUUID();
        propose(P2, taxBill, tax("OURO", 7)).andExpect(status().isCreated());
        voteBill(P2, taxBill.toString(), false).andExpect(status().isCreated());
        voteBill(P3, taxBill.toString(), true)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bills.open", hasSize(0)))
                .andExpect(jsonPath("$.bills.recent[0].status", equalTo("APROVADO")));
        mockMvc.perform(get("/api/v1/worlds/{w}/countries/PI/politics", worldId)
                        .header("Authorization", TOKENS.get(P1.id())))
                .andExpect(jsonPath("$.taxes.OURO", equalTo(7)));

        // Governador: nomeado pelo chefe de Estado, constrói na própria província.
        command(P2, UUID.randomUUID(), "/countries/PI/governors/pi-teresina", Map.of("accountId", P2.id()))
                .andExpect(status().isForbidden());
        command(P1, UUID.randomUUID(), "/countries/PI/governors/pi-teresina", Map.of("accountId", P2.id()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.politics.governors[?(@.provinceId == 'pi-teresina')].provinceName",
                        contains("Teresina")))
                .andExpect(jsonPath("$.politics.governors[?(@.provinceId == 'pi-teresina')].governor.accountId",
                        contains(P2.id())));
        command(P1, UUID.randomUUID(), "/countries/PI/governors/ce-fortaleza", Map.of("accountId", P2.id()))
                .andExpect(status().isConflict());
        command(P2, UUID.randomUUID(), "/provinces/pi-teresina/build", Map.of("type", "HOSPITAL", "count", 1))
                .andExpect(jsonPath("$.code", equalTo("NOT_ENOUGH_TREASURY")));
        command(P3, UUID.randomUUID(), "/provinces/pi-teresina/build", Map.of("type", "HOSPITAL", "count", 1))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code", equalTo("NOT_A_BUILDER")));

        // O ministro renuncia e perde o voto; o chefe de Estado passa o cargo e deixa de vetar.
        command(P3, UUID.randomUUID(), "/countries/PI/cabinet/resign", Map.of())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.politics.cabinet.ECONOMIA").doesNotExist());
        bills(P3).andExpect(jsonPath("$.legislator", equalTo(false)));
        command(P1, UUID.randomUUID(), "/countries/PI/head", Map.of("accountId", P2.id()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.politics.head.accountId", equalTo(P2.id())));
        bills(P2).andExpect(jsonPath("$.canVeto", equalTo(true)));
        bills(P1).andExpect(jsonPath("$.canVeto", equalTo(false)));
    }

    @Test
    void aNewHeadOfStateLeavesEveryMinistryVacant() throws Exception {
        command(P1, UUID.randomUUID(), "/countries/PI/cabinet/ECONOMIA", Map.of("accountId", P3.id()))
                .andExpect(status().isCreated());

        // Próxima eleição: o mesmo chefe é reeleito, e mesmo assim o gabinete fica vago.
        clock.advance(Duration.ofDays(7));
        politics(P1).andExpect(jsonPath("$.election.phase", equalTo("VOTACAO")));
        vote(P1, "PRESIDENCIAL", partyA);
        clock.advance(Duration.ofHours(24));
        politics(P1)
                .andExpect(jsonPath("$.previous.president.accountId", equalTo(P1.id())))
                .andExpect(jsonPath("$.head.accountId", equalTo(P1.id())))
                .andExpect(jsonPath("$.cabinet.ECONOMIA").doesNotExist());
    }

    @Test
    void citizensAreListedForAppointmentsAndVotesShowWhenTheyWereCast() throws Exception {
        mockMvc.perform(get("/api/v1/worlds/{w}/countries/PI/citizens", worldId)
                        .header("Authorization", TOKENS.get(P3.id())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[2].accountId", equalTo(P3.id())))
                .andExpect(jsonPath("$[2].level", equalTo(15)));
        politics(P1).andExpect(jsonPath("$.previous.presidential[0].voters[0].at", notNullValue()));
    }

    private ResultActions politics(Player viewer) throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/{w}/countries/PI/politics", worldId)
                .header("Authorization", TOKENS.get(viewer.id())));
    }

    private Map<String, Object> tax(String resource, int percent) {
        return Map.of("kind", "IMPOSTO", "title", "Imposto sobre " + resource, "description", "Arrecadação",
                "resource", resource, "percent", percent);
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

    private ResultActions bills(Player viewer) throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/{w}/countries/PI/bills", worldId)
                .header("Authorization", TOKENS.get(viewer.id())));
    }

    private ResultActions propose(Player player, UUID commandId, Map<String, Object> body) throws Exception {
        return command(player, commandId, "/countries/PI/bills", body);
    }

    private ResultActions voteBill(Player player, String billId, boolean approve) throws Exception {
        return command(player, UUID.randomUUID(), "/countries/PI/bills/" + billId + "/vote",
                Map.of("approve", approve));
    }

    private ResultActions veto(Player player, String billId) throws Exception {
        return command(player, UUID.randomUUID(), "/countries/PI/bills/" + billId + "/veto", Map.of());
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
