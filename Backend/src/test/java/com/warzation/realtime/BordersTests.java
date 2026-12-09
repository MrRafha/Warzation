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
import com.warzation.application.world.BordersDay;
import com.warzation.domain.world.WorldRepository;
import com.warzation.domain.politics.ProvinceGovernor;
import com.warzation.domain.politics.ProvinceGovernorRepository;
import com.warzation.domain.world.WorldProvince;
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
 * Fronteiras e vistos (Docs/01, seção 8.8, parte 6e da Etapa A2): a lei abre
 * ou fecha, o estrangeiro só entra com visto, o visto cai por revogação ou
 * pelo 4º aprovado, e a taxa noturna sai do tesouro das províncias.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:borders;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class BordersTests {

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
    private WorldRepository worlds;

    @Autowired
    private WorldCountryRepository countries;

    @Autowired
    private WorldProvinceRepository provinces;

    @Autowired
    private ProvinceGovernorRepository governors;

    @Autowired
    private BordersDay bordersDay;

    @Autowired
    private TransactionTemplate transactions;

    @Autowired
    private MutableClock clock;

    private String worldId;

    /** Jogador 1 chefia o Piauí (e, no teste do limite, mais três países); Jogador 2 chefia o Ceará, onde está o 3. */
    @BeforeEach
    void setUp() {
        clock.set(ClockTestSupport.T0);
        for (Player player : List.of(P1, P2, P3)) {
            String previous = worldService.account(player).activeWorldId();
            if (previous != null) {
                worldService.leave(player, UUID.randomUUID(), previous);
            }
        }
        worldId = worldService.create(P1, UUID.randomUUID(), "nordeste-teste", "Mundo das fronteiras").world().id();
        worldService.join(P1, UUID.randomUUID(), worldId, "PI");
        worldService.join(P2, UUID.randomUUID(), worldId, "CE");
        worldService.join(P3, UUID.randomUUID(), worldId, "CE");
        transactions.executeWithoutResult(status -> {
            for (String id : List.of("PI", "MA", "RN", "PB")) {
                countries.findById(new WorldKey(worldId, id)).orElseThrow().setHead(P1.id());
            }
            countries.findById(new WorldKey(worldId, "CE")).orElseThrow().setHead(P2.id());
        });
    }

    @Test
    void thePressCensorshipLawPassesLikeTheBorders() throws Exception {
        propose(Map.of("kind", "CENSURA_DE_IMPRENSA", "title", "Mordaça", "description", "Texto", "closed", false))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.closed", equalTo("a imprensa já está livre")));
        String law = open(propose(Map.of("kind", "CENSURA_DE_IMPRENSA", "title", "Mordaça", "description", "Texto",
                "closed", true)).andExpect(status().isCreated()));
        command(P1, "/countries/PI/bills/" + law + "/vote", Map.of("approve", true)).andExpect(status().isCreated());
        clock.advance(Duration.ofHours(24));
        mockMvc.perform(get("/api/v1/worlds/{w}/countries/PI/politics", worldId)
                .header("Authorization", "Bearer token-de-teste-jogador-1"))
                .andExpect(jsonPath("$.pressCensored", equalTo(true)));
    }

    @Test
    void closedBordersNeedAVisaAndTheHeadDecides() throws Exception {
        propose(Map.of("kind", "POLITICA_DE_FRONTEIRAS", "title", "Muro", "description", "Texto", "closed", false))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.closed", equalTo("as fronteiras já estão abertas")));
        String law = open(propose(Map.of("kind", "POLITICA_DE_FRONTEIRAS", "title", "Muro", "description", "Texto",
                "closed", true)).andExpect(status().isCreated()));
        command(P1, "/countries/PI/bills/" + law + "/vote", Map.of("approve", true)).andExpect(status().isCreated());
        clock.advance(Duration.ofHours(24));
        visas(P3, "PI").andExpect(status().isOk()).andExpect(jsonPath("$.bordersClosed", equalTo(true)))
                .andExpect(jsonPath("$.canRequest", equalTo(true)))
                .andExpect(jsonPath("$.myVisa", nullValue()));

        // Sem visto, a viagem não sai do Ceará.
        quote(P3, "pi-teresina").andExpect(jsonPath("$.visasNeeded[*].id", equalTo(List.of("PI"))));
        command(P3, "/me/travel", Map.of("provinceId", "pi-teresina")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("VISA_REQUIRED")));

        command(P3, "/countries/PI/visas", Map.of()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.visas.myVisa", equalTo("PENDENTE")));
        command(P3, "/countries/PI/visas", Map.of()).andExpect(status().isConflict());
        command(P2, "/countries/PI/visas/jogador-3/approve", Map.of()).andExpect(status().isForbidden());
        visas(P1, "PI").andExpect(jsonPath("$.pending[*].accountId", equalTo(List.of(P3.id()))))
                .andExpect(jsonPath("$.pending[0].citizenship", equalTo("Ceará")));
        command(P1, "/countries/PI/visas/jogador-3/approve", Map.of()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.visas.approved[*].accountId", equalTo(List.of(P3.id()))));
        quote(P3, "pi-teresina").andExpect(jsonPath("$.visasNeeded", hasSize(0)));

        // Revogado, volta a precisar.
        command(P1, "/countries/PI/visas/jogador-3/revoke", Map.of()).andExpect(status().isCreated());
        quote(P3, "pi-teresina").andExpect(jsonPath("$.visasNeeded[*].id", equalTo(List.of("PI"))));
        // Cidadão não pede visto.
        command(P1, "/countries/PI/visas", Map.of()).andExpect(status().isConflict());
    }

    @Test
    void theFourthApprovedVisaDropsTheOldest() throws Exception {
        for (String country : List.of("PI", "MA", "RN", "PB")) {
            command(P3, "/countries/" + country + "/visas", Map.of()).andExpect(status().isCreated());
            command(P1, "/countries/" + country + "/visas/jogador-3/approve", Map.of())
                    .andExpect(status().isCreated());
            clock.advance(Duration.ofMinutes(1));
        }
        visas(P3, "PI").andExpect(jsonPath("$.myVisa", equalTo("SUBSTITUIDO")))
                .andExpect(jsonPath("$.canRequest", equalTo(true)));
        visas(P3, "MA").andExpect(jsonPath("$.myVisa", equalTo("APROVADO")));
        visas(P3, "PB").andExpect(jsonPath("$.myVisa", equalTo("APROVADO")));
    }

    @Autowired
    private com.warzation.application.world.ProvinceProductionDay productionDay;

    @Test
    void everyNightTheProvinceProducesTenUnitsPerPercentOfRegionBonus() {
        transactions.executeWithoutResult(status ->
                productionDay.apply(worlds.findById(worldId).orElseThrow(), 1, clock.offsetNow()));
        // Floriano: couro +13%, TRM +10%, petróleo e ouro +3%. O diamante (+13%) não entra no tesouro.
        WorldProvince floriano = provinces.findById(new WorldKey(worldId, "pi-floriano")).orElseThrow();
        assertThat(floriano.treasury(com.warzation.domain.economy.Resource.COURO)).isEqualTo(130);
        assertThat(floriano.treasury(com.warzation.domain.economy.Resource.TRM)).isEqualTo(100);
        assertThat(floriano.treasury(com.warzation.domain.economy.Resource.PETROLEO)).isEqualTo(30);
        assertThat(floriano.treasury(com.warzation.domain.economy.Resource.OURO)).isEqualTo(30);
        assertThat(floriano.treasuryMoney()).isZero();
    }

    @Test
    void theNightlyFeeComesFromTheProvincesOrTheBordersOpen() {
        transactions.executeWithoutResult(status -> {
            countries.findById(new WorldKey(worldId, "PI")).orElseThrow().setBordersClosed(true);
            countries.findById(new WorldKey(worldId, "CE")).orElseThrow().setBordersClosed(true);
            provinces.findByWorldId(worldId).stream().filter(p -> "PI".equals(p.getCountryId()))
                    .forEach(p -> p.changeTreasury(5_000, Map.of()));
            provinces.findById(new WorldKey(worldId, "ce-sobral")).orElseThrow().changeTreasury(5_000, Map.of());
        });
        transactions.executeWithoutResult(status ->
                bordersDay.apply(worlds.findById(worldId).orElseThrow(), 1, clock.offsetNow()));
        // Dois países fechados: 500 × 2 por província.
        assertThat(provinces.findById(new WorldKey(worldId, "pi-floriano")).orElseThrow().treasuryMoney())
                .isEqualTo(4_000);
        assertThat(countries.findById(new WorldKey(worldId, "PI")).orElseThrow().isBordersClosed()).isTrue();
        // Fortaleza e Juazeiro não têm saldo: o Ceará abre e Sobral não paga.
        assertThat(countries.findById(new WorldKey(worldId, "CE")).orElseThrow().isBordersClosed()).isFalse();
        assertThat(provinces.findById(new WorldKey(worldId, "ce-sobral")).orElseThrow().treasuryMoney())
                .isEqualTo(5_000);
    }

    private ResultActions visas(Player viewer, String countryId) throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/{w}/countries/{c}/visas", worldId, countryId)
                .header("Authorization", TOKENS.get(viewer.id())));
    }

    private ResultActions quote(Player viewer, String provinceId) throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/{w}/me/travel", worldId).param("to", provinceId)
                .header("Authorization", TOKENS.get(viewer.id())));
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
