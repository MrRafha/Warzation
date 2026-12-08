package com.warzation.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.lessThan;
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
import com.warzation.domain.politics.ProvinceGovernor;
import com.warzation.domain.politics.ProvinceGovernorRepository;
import com.warzation.domain.world.WorldCountryRepository;
import com.warzation.domain.world.WorldKey;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import com.warzation.domain.world.WorldProvinceRepository;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Guerra de independência (Docs/01, seção 9.6, parte 3d2 da Etapa A3).
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:independencewar;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class IndependenceWarTests {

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
    private JdbcTemplate jdbc;

    @Autowired
    private com.warzation.application.world.IndependenceWar independenceWar;

    @Autowired
    private TransactionTemplate transactions;

    @Autowired
    private MutableClock clock;

    private String worldId;

    /** Jogador 1 chefia o Piauí; o 2 chefia o Ceará, de que o 3 também é cidadão. Sem bônus: dano = poder bruto. */
    @BeforeEach
    void twoCountries() {
        clock.set(ClockTestSupport.T0);
        for (Player player : List.of(P1, P2, P3)) {
            String previous = worldService.account(player).activeWorldId();
            if (previous != null) {
                worldService.leave(player, UUID.randomUUID(), previous);
            }
        }
        worldId = worldService.create(P1, UUID.randomUUID(), "nordeste-teste", "Mundo em guerra").world().id();
        worldService.join(P1, UUID.randomUUID(), worldId, "PI");
        worldService.join(P2, UUID.randomUUID(), worldId, "CE");
        worldService.join(P3, UUID.randomUUID(), worldId, "CE");
        transactions.executeWithoutResult(status -> {
            countries.findById(new WorldKey(worldId, "PI")).orElseThrow().setHead(P1.id());
            countries.findById(new WorldKey(worldId, "CE")).orElseThrow().setHead(P2.id());
            governors.save(new ProvinceGovernor(worldId, "ce-sobral", P3.id(), clock.offsetNow()));
        });
        jdbc.update("update world_players set level = 1, skill_quartel = 0, skill_tecnicas = 0, hp = 100"
                + " where world_id = ?", worldId);
        jdbc.update("update world_provinces set building_escola = 3, building_hospital = 1"
                + " where world_id = ? and id = 'ce-sobral'", worldId);
    }

    @Test
    void threeSignaturesStartTheWarAndTheRebelsFoundAState() throws Exception {
        jdbc.update("update accounts set created_at = ?", clock.offsetNow().minusDays(30));
        jdbc.update("update world_players set level = 20, diamonds = 1000 where world_id = ?", worldId);
        independence(P2).andExpect(jsonPath("$.provinceProblem", nullValue()))
                .andExpect(jsonPath("$.indexSum", equalTo(0)))
                .andExpect(jsonPath("$.myProblem", equalTo("assina quem está na província, fora de viagem")));
        for (Player player : List.of(P1, P2, P3)) {
            moveTo(player, "pi-floriano");
        }
        jdbc.update("update world_players set level = 19 where world_id = ? and account_id = ?", worldId, P3.id());
        sign(P3).andExpect(status().isConflict()).andExpect(jsonPath("$.code", equalTo("INDEPENDENCE_NOT_ALLOWED")));
        jdbc.update("update world_players set level = 20 where world_id = ? and account_id = ?", worldId, P3.id());

        sign(P2).andExpect(status().isCreated())
                .andExpect(jsonPath("$.independence.declaration.status", equalTo("ABERTA")))
                .andExpect(jsonPath("$.independence.declaration.signers[0].motto", equalTo("Floriano livre")))
                .andExpect(jsonPath("$.independence.myProblem", equalTo("você já assinou")));
        assertThat(jdbc.queryForObject("select diamonds from world_players where world_id = ? and account_id = ?",
                Integer.class, worldId, P2.id())).isEqualTo(750);
        // A classe Rebelde assina pela metade: 125 diamantes.
        jdbc.update("update world_players set player_class = 'REBELDE' where world_id = ? and account_id = ?",
                worldId, P3.id());
        sign(P3).andExpect(status().isCreated());
        assertThat(jdbc.queryForObject("select diamonds from world_players where world_id = ? and account_id = ?",
                Integer.class, worldId, P3.id())).isEqualTo(875);
        // Quem assina não precisa ser cidadão: o chefe do Piauí também pode.
        sign(P1).andExpect(status().isCreated())
                .andExpect(jsonPath("$.independence.declaration.status", equalTo("GUERRA")));
        wars(P1).andExpect(jsonPath("$.active[0].kind", equalTo("INDEPENDENCIA")))
                .andExpect(jsonPath("$.country.happiness.value", equalTo(90)));
        String warId = objectMapper.readTree(wars(P1).andReturn().getResponse().getContentAsString())
                .at("/active/0/id").asText();

        clock.advance(Duration.ofMinutes(5));
        // Nível 20: +57%. Da própria província, sem perda; de Teresina (a menos de 1.000 km), −10%.
        command(P2, "/wars/" + warId + "/attack", Map.of("side", "ATAQUE")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.hit.damage", equalTo(942)));
        moveTo(P1, "pi-teresina");
        command(P1, "/wars/" + warId + "/attack", Map.of("side", "DEFESA")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.hit.damage", equalTo(847)));

        clock.advance(Duration.ofHours(24));
        wars(P1).andExpect(jsonPath("$.recent[0].result", equalTo("ATAQUE")));
        String state = jdbc.queryForObject("select country_id from world_provinces where world_id = ?"
                + " and id = 'pi-floriano'", String.class, worldId);
        assertThat(state).startsWith("I");
        assertThat(citizenship(P2)).isEqualTo(state);
        assertThat(citizenship(P1)).isEqualTo("PI");
        assertThat(jdbc.queryForObject("select head_account_id from world_countries where world_id = ? and id = 'CE'",
                String.class, worldId)).isNull();

        // Fundado o Estado, os três assinantes ganham 1.000 diamantes.
        transactions.executeWithoutResult(status -> independenceWar.awardFounders(worldId, state));
        assertThat(jdbc.queryForObject("select diamonds from world_players where world_id = ? and account_id = ?",
                Integer.class, worldId, P2.id())).isEqualTo(1750);
        // E a insígnia İsyancı, uma vez só.
        transactions.executeWithoutResult(status -> independenceWar.awardFounders(worldId, state));
        assertThat(jdbc.queryForObject("select count(*) from player_badges where world_id = ? and badge = 'ISYANCI'",
                Integer.class, worldId)).isEqualTo(3);
    }

    private String openWar() throws Exception {
        String law = objectMapper.readTree(command(P1, "/countries/PI/bills", Map.of("kind", "AUTORIZACAO_DE_GUERRA",
                "title", "Guerra", "description", "Texto", "provinceId", "pi-parnaiba",
                "targetProvinceId", "ce-sobral")).andExpect(status().isCreated()).andReturn().getResponse()
                .getContentAsString()).at("/billId").asText();
        command(P1, "/countries/PI/bills/" + law + "/vote", Map.of("approve", true)).andExpect(status().isCreated());
        return objectMapper.readTree(wars(P1).andReturn().getResponse().getContentAsString())
                .at("/active/0/id").asText();
    }

    private ResultActions auto(Player player, String warId, String side, String mode) throws Exception {
        return command(player, "/wars/" + warId + "/auto", Map.of("side", side, "mode", mode));
    }

    private String citizenship(Player player) {
        return jdbc.queryForObject("select citizenship_country_id from world_players where world_id = ?"
                + " and account_id = ?", String.class, worldId, player.id());
    }

    private ResultActions independence(Player player) throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/{w}/provinces/pi-floriano/independence", worldId)
                .header("Authorization", TOKENS.get(player.id())));
    }

    private ResultActions sign(Player player) throws Exception {
        return command(player, "/provinces/pi-floriano/independence/sign", Map.of("motto", "Floriano livre"));
    }

    private long xpOf(Player player) {
        return jdbc.queryForObject("select level * 1000000 + xp from world_players where world_id = ? and account_id = ?",
                Long.class, worldId, player.id());
    }


    private void moveTo(Player player, String provinceId) {
        jdbc.update("update world_players set location_province_id = ? where world_id = ? and account_id = ?",
                provinceId, worldId, player.id());
    }

    private String owner(String provinceId) {
        return provinces.findById(new WorldKey(worldId, provinceId)).orElseThrow().getCountryId();
    }


    private ResultActions wars(Player viewer) throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/{w}/wars", worldId)
                .header("Authorization", TOKENS.get(viewer.id())));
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
