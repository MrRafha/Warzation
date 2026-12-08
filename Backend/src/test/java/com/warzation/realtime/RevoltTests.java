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
import com.warzation.domain.skill.PlayerClass;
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
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Felicidade do povo e revolta (Docs/01, seções 8.3 e 9.5, parte 3d1 da
 * Etapa A3).
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:revolt;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class RevoltTests {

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
    void theRebelsWinAndTakeTheGovernment() throws Exception {
        jdbc.update("update world_countries set government_form = 'DITADURA' where world_id = ? and id = 'PI'", worldId);
        citizenOf(P2, "PI");
        // Quem chefia outro país não assume pela revolta.
        jdbc.update("update world_countries set head_account_id = null where world_id = ? and id = 'CE'", worldId);
        command(P2, "/wars/revolt", Map.of()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("REVOLT_NOT_ALLOWED")));
        // Impostos somando 300% tiram 60 da felicidade.
        jdbc.update("update world_countries set tax_diamante = 60, tax_couro = 60, tax_trm = 60, tax_petroleo = 60,"
                + " tax_ouro = 60 where world_id = ? and id = 'PI'", worldId);
        wars(P2).andExpect(jsonPath("$.country.happiness.value", equalTo(40)))
                .andExpect(jsonPath("$.country.revoltProblem", nullValue()));
        mockMvc.perform(get("/api/v1/worlds/{w}/countries/PI/politics", worldId)
                .header("Authorization", TOKENS.get(P2.id())))
                .andExpect(jsonPath("$.happiness.value", equalTo(40)));

        // A força de quem abre é o primeiro golpe, sem gastar o grátis. Classe Rebelde: +30% do lado rebelde.
        transactions.executeWithoutResult(status -> ReflectionTestUtils.setField(
                players.findById(new WorldPlayerKey(worldId, P2.id())).orElseThrow(), "playerClass",
                PlayerClass.REBELDE));
        command(P2, "/wars/revolt", Map.of()).andExpect(status().isOk())
                .andExpect(jsonPath("$.active[0].kind", equalTo("REVOLTA")))
                .andExpect(jsonPath("$.active[0].attackDamage", equalTo(780)))
                .andExpect(jsonPath("$.freeAttackReadyAt", nullValue()))
                .andExpect(jsonPath("$.country.happiness.value", equalTo(10)));
        command(P2, "/wars/revolt", Map.of()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("REVOLT_NOT_ALLOWED")));
        String revolt = objectMapper.readTree(wars(P2).andReturn().getResponse().getContentAsString())
                .at("/active/0/id").asText();
        clock.advance(Duration.ofMinutes(5));
        // De qualquer lugar, mas só cidadão do país.
        moveTo(P1, "ce-fortaleza");
        command(P1, "/wars/" + revolt + "/attack", Map.of("side", "DEFESA")).andExpect(status().isCreated());
        command(P3, "/wars/" + revolt + "/attack", Map.of("side", "ATAQUE")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_CITIZEN")));
        command(P2, "/wars/" + revolt + "/attack", Map.of("side", "ATAQUE")).andExpect(status().isCreated());

        clock.advance(Duration.ofHours(24));
        wars(P2).andExpect(jsonPath("$.recent[0].result", equalTo("ATAQUE")))
                .andExpect(jsonPath("$.country.revoltProblem", equalTo("a última revolta acabou há menos de 3 dias")));
        assertThat(jdbc.queryForObject("select head_account_id from world_countries where world_id = ? and id = 'PI'",
                String.class, worldId)).isEqualTo(P2.id());
        assertThat(jdbc.queryForObject("select government_form from world_countries where world_id = ? and id = 'PI'",
                String.class, worldId)).isEqualTo("REPUBLICA");
        assertThat(jdbc.queryForObject("select count(*) from elections where world_id = ? and country_id = 'PI'"
                + " and closed_at is null", Integer.class, worldId)).isEqualTo(1);
        command(P2, "/countries/PI/bills", Map.of("kind", "AUTORIZACAO_DE_GUERRA", "title", "Guerra", "description",
                "Texto", "provinceId", "pi-parnaiba", "targetProvinceId", "ce-sobral"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.targetProvinceId",
                        equalTo("depois de uma revolta vencida, 48 horas sem declarar guerra de conquista")));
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

    private void citizenOf(Player player, String countryId) {
        jdbc.update("update world_players set citizenship_country_id = ? where world_id = ? and account_id = ?",
                countryId, worldId, player.id());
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
