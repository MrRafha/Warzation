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
 * Guerra automática e operação militar (Docs/01, seção 9.4, parte 3c da
 * Etapa A3): os golpes vencidos são dados quando alguém abre as guerras ou
 * quando a guerra termina, na ordem e com o HP de cada instante.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:autowar;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class AutoWarTests {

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
    void normalAutoHitsTwiceAnHourAndStopsWhenThePlayerLeaves() throws Exception {
        String warId = openWar();
        clock.advance(Duration.ofMinutes(30));
        moveTo(P1, "pi-parnaiba");
        auto(P1, warId, "ATAQUE", "NORMAL").andExpect(status().isOk())
                .andExpect(jsonPath("$.auto.mode", equalTo("NORMAL")))
                .andExpect(jsonPath("$.active[0].top[0].hits", equalTo(1)));
        // 30 min depois, golpe com HP; com 60, o grátis de novo.
        clock.advance(Duration.ofMinutes(60));
        wars(P1).andExpect(jsonPath("$.active[0].top[0].hits", equalTo(3)))
                .andExpect(jsonPath("$.auto.nextAt", equalTo("2026-11-16T14:00:00Z")));
        moveTo(P1, "pi-teresina");
        clock.advance(Duration.ofMinutes(30));
        wars(P1).andExpect(jsonPath("$.auto", nullValue()))
                .andExpect(jsonPath("$.active[0].top[0].hits", equalTo(3)));
    }

    @Test
    void autoHitsCountWhenTheWarEndsWithNobodyOnline() throws Exception {
        String warId = openWar();
        clock.advance(Duration.ofMinutes(30));
        moveTo(P1, "pi-parnaiba");
        auto(P1, warId, "ATAQUE", "NORMAL").andExpect(status().isOk());
        clock.advance(Duration.ofHours(30));
        wars(P2).andExpect(jsonPath("$.recent[0].result", equalTo("ATAQUE")))
                .andExpect(jsonPath("$.recent[0].top[0].hits", greaterThanOrEqualTo(24)));
        assertThat(owner("ce-sobral")).isEqualTo("PI");
        wars(P1).andExpect(jsonPath("$.auto", nullValue()));
    }

    @Test
    void fullFocusRefillsHpWithPills() throws Exception {
        String warId = openWar();
        clock.advance(Duration.ofMinutes(30));
        moveTo(P1, "pi-parnaiba");
        jdbc.update("update world_players set pills = 1000 where world_id = ? and account_id = ?", worldId, P1.id());
        auto(P1, warId, "ATAQUE", "FOCO_TOTAL").andExpect(status().isOk());
        clock.advance(Duration.ofMinutes(60));
        // Golpes aos 0, 10, ..., 60 minutos: o grátis e seis com HP completado por pílulas.
        wars(P1).andExpect(jsonPath("$.active[0].top[0].hits", equalTo(7)))
                .andExpect(jsonPath("$.pills", lessThan(1000)));
    }

    @Test
    void theOperationHitsOnceAnHourWithTheFreeAttack() throws Exception {
        moveTo(P2, "ce-fortaleza");
        long xp = xpOf(P2);
        command(P2, "/wars/operation", Map.of()).andExpect(status().isOk())
                .andExpect(jsonPath("$.auto.kind", equalTo("OPERACAO")))
                .andExpect(jsonPath("$.operation.province.id", equalTo("ce-fortaleza")))
                .andExpect(jsonPath("$.operation.top[0].hits", equalTo(1)));
        clock.advance(Duration.ofHours(3));
        wars(P2).andExpect(jsonPath("$.operation.top[0].hits", equalTo(4)))
                .andExpect(jsonPath("$.active", hasSize(0)));
        assertThat(xpOf(P2)).isGreaterThan(xp);
        command(P2, "/wars/auto/stop", Map.of()).andExpect(status().isOk())
                .andExpect(jsonPath("$.auto", nullValue()));
        clock.advance(Duration.ofHours(2));
        wars(P2).andExpect(jsonPath("$.operation.top[0].hits", equalTo(4)));
    }

    @Test
    void autoNeedsTheWarZone() throws Exception {
        String warId = openWar();
        auto(P1, warId, "ATAQUE", "NORMAL").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_IN_WAR_ZONE")));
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
