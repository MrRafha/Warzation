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
 * Monarquia constitucional (Docs/01, seção 8.1, parte 6b da Etapa A2): a lei
 * com o candidato a monarca, herdeiros, títulos, prestígio, regente,
 * primeiro-ministro interino e sucessão.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:monarchy;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class MonarchyTests {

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

    @Autowired
    private com.warzation.application.world.Monarchy monarchy;

    @Autowired
    private com.warzation.domain.politics.NobleTitleRepository titles;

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
        worldId = worldService.create(P1, UUID.randomUUID(), "nordeste-teste", "Mundo do rei").world().id();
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
    void theRepublicCrownsAMonarchWhoNamesAnHeirGrantsTitlesAndIsReplacedByTheRegent() throws Exception {
        setLevel(P3, 20);
        for (Player player : List.of(P1, P2, P3)) {
            ageAccount(player);
        }
        propose(P1, monarchyOf(null)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.accountId", equalTo("a monarquia precisa do candidato a monarca")));
        String formBill = open(propose(P1, monarchyOf(P1)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.bills.open[0].majority", equalTo("ABSOLUTA_70")))
                .andExpect(jsonPath("$.bills.open[0].params", equalTo("MONARQUIA_CONSTITUCIONAL:" + P1.id()))));
        voteBill(P1, formBill, true).andExpect(status().isCreated());
        voteBill(P2, formBill, true).andExpect(status().isCreated());
        clock.advance(Duration.ofHours(24));

        // O presidente vira monarca; o primeiro-ministro sai do maior partido, sem o monarca.
        politics(P1).andExpect(jsonPath("$.governmentForm", equalTo("MONARQUIA_CONSTITUCIONAL")))
                .andExpect(jsonPath("$.head.accountId", equalTo(P1.id())))
                .andExpect(jsonPath("$.primeMinister.accountId", equalTo(P3.id())))
                .andExpect(jsonPath("$.monarchy.prestige", equalTo(0)))
                .andExpect(jsonPath("$.monarchy.heir1", nullValue()))
                .andExpect(jsonPath("$.election.presidential", hasSize(0)));
        bills(P1).andExpect(jsonPath("$.legislator", equalTo(true)))
                .andExpect(jsonPath("$.canReturn", equalTo(true)));

        // Títulos: só o monarca dá, com limite por grau.
        command(P3, UUID.randomUUID(), "/countries/PI/titles", Map.of("accountId", P2.id(), "rank", "DUQUE"))
                .andExpect(status().isForbidden());
        command(P1, UUID.randomUUID(), "/countries/PI/titles", Map.of("accountId", P2.id(), "rank", "DUQUE"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.politics.monarchy.titles[0].person.accountId", equalTo(P2.id())))
                .andExpect(jsonPath("$.politics.monarchy.titles[0].rank", equalTo("DUQUE")));

        // Herdeiro: o monarca indica, o indicado não vota, o primeiro-ministro não pode.
        propose(P3, heir(P2)).andExpect(status().isForbidden());
        propose(P1, heir(P3)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.accountId", equalTo("o primeiro-ministro não pode ser herdeiro")));
        String heirBill = open(propose(P1, heir(P2)).andExpect(status().isCreated()));
        voteBill(P2, heirBill, true).andExpect(status().isForbidden());
        voteBill(P1, heirBill, true).andExpect(status().isCreated());
        voteBill(P3, heirBill, true).andExpect(status().isCreated());
        clock.advance(Duration.ofHours(24));
        politics(P3).andExpect(jsonPath("$.monarchy.heir1.accountId", equalTo(P2.id())))
                .andExpect(jsonPath("$.monarchy.regent", nullValue()));
        // O herdeiro deixa a cadeira.
        bills(P2).andExpect(jsonPath("$.legislator", equalTo(false)));

        // Prestígio: +2 com voto do monarca nas últimas 24 horas, −3 sem, nunca abaixo de 0. Com a felicidade em 50
        // (impostos somando 250%), o povo não mexe no prestígio.
        jdbc.update("update world_countries set tax_couro = 50, tax_trm = 50, tax_petroleo = 50, tax_ouro = 50,"
                + " tax_diamante = 50 where world_id = ? and id = 'PI'", worldId);
        assertThat(prestigeAfterNight()).isEqualTo(0);
        clock.advance(Duration.ofHours(1));
        transactions.executeWithoutResult(status -> {
            var country = countries.findById(new WorldKey(worldId, "PI")).orElseThrow();
            country.monarchVoted(clock.offsetNow());
        });
        assertThat(prestigeAfterNight()).isEqualTo(2);

        // 48 horas sem o monarca votar: o 1º herdeiro rege e devolve projetos.
        clock.advance(Duration.ofHours(48));
        politics(P3).andExpect(jsonPath("$.monarchy.regent.accountId", equalTo(P2.id())));
        String law = open(propose(P3, Map.of("kind", "LEI_GENERICA", "title", "Lei", "description", "Texto"))
                .andExpect(status().isCreated()));
        returnBill(P2, law).andExpect(status().isCreated());

        // Primeiro-ministro interino: só com o cargo vago, pelo monarca ou regente.
        command(P1, UUID.randomUUID(), "/countries/PI/prime-minister", Map.of("accountId", P3.id()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code", equalTo("OFFICE_TAKEN")));
        transactions.executeWithoutResult(status ->
                countries.findById(new WorldKey(worldId, "PI")).orElseThrow().setPrimeMinister(null));
        command(P3, UUID.randomUUID(), "/countries/PI/prime-minister", Map.of("accountId", P3.id()))
                .andExpect(status().isForbidden());
        command(P2, UUID.randomUUID(), "/countries/PI/prime-minister", Map.of("accountId", P3.id()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.politics.primeMinister.accountId", equalTo(P3.id())));

        // Monarca 7 dias sem entrar no jogo: o trono passa ao herdeiro, que deixa de ser herdeiro.
        jdbc.update("UPDATE world_players SET last_seen_at = ? WHERE world_id = ? AND account_id = ?",
                clock.offsetNow().minusDays(8), worldId, P1.id());
        politics(P3).andExpect(jsonPath("$.governmentForm", equalTo("MONARQUIA_CONSTITUCIONAL")))
                .andExpect(jsonPath("$.head.accountId", equalTo(P2.id())))
                .andExpect(jsonPath("$.monarchy.heir1", nullValue()))
                .andExpect(jsonPath("$.monarchy.prestige", equalTo(2)));
    }

    @Test
    void withoutAnHeirTheThroneFallsTheTitlesGoAndThePrimeMinisterLeadsTheRepublic() throws Exception {
        transactions.executeWithoutResult(status -> {
            var country = countries.findById(new WorldKey(worldId, "PI")).orElseThrow();
            country.changeForm(GovernmentForm.MONARQUIA_CONSTITUCIONAL, clock.offsetNow());
            country.crown(P1.id(), clock.offsetNow(), true);
            country.setPrimeMinister(P3.id());
            titles.save(new com.warzation.domain.politics.NobleTitle(worldId, "PI", P2.id(),
                    com.warzation.domain.politics.NobleTitle.Rank.BARAO, clock.offsetNow()));
        });
        politics(P3).andExpect(jsonPath("$.monarchy.titles", hasSize(1)));

        jdbc.update("UPDATE world_players SET last_seen_at = ? WHERE world_id = ? AND account_id = ?",
                clock.offsetNow().minusDays(8), worldId, P1.id());
        politics(P3).andExpect(jsonPath("$.governmentForm", equalTo("REPUBLICA")))
                .andExpect(jsonPath("$.head.accountId", equalTo(P3.id())))
                .andExpect(jsonPath("$.primeMinister", nullValue()))
                .andExpect(jsonPath("$.monarchy", nullValue()));
        assertThat(titles.findByWorldIdAndCountryIdOrderByGrantedAt(worldId, "PI")).isEmpty();
    }

    private int prestigeAfterNight() {
        return transactions.execute(status -> {
            var country = countries.findById(new WorldKey(worldId, "PI")).orElseThrow();
            monarchy.nightlyPrestige(worldId, country, clock.offsetNow());
            return country.getDynastyPrestige();
        });
    }

    private static Map<String, Object> monarchyOf(Player monarch) {
        Map<String, Object> body = new HashMap<>(Map.of("kind", "FORMA_DE_GOVERNO", "title", "Coroa",
                "description", "Texto", "form", "MONARQUIA_CONSTITUCIONAL"));
        if (monarch != null) {
            body.put("accountId", monarch.id());
        }
        return body;
    }

    private static Map<String, Object> heir(Player heir) {
        return Map.of("kind", "APROVACAO_DE_HERDEIRO", "title", "Herdeiro", "description", "Texto",
                "accountId", heir.id());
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
