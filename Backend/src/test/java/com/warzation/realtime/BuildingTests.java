package com.warzation.realtime;

import static org.hamcrest.Matchers.equalTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.warzation.application.clock.ClockTestSupport;
import com.warzation.application.clock.ClockTestSupport.MutableClock;
import com.warzation.application.player.Player;
import com.warzation.application.world.WorldService;
import com.warzation.domain.economy.Resource;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import java.util.HashMap;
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

/** Tesouro da província, prédios, índices e carreira acadêmica (Docs/01, seção 7). */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:buildings;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class BuildingTests {

    private static final String TOKEN = "Bearer token-de-teste-jogador-1";
    private static final Player PLAYER = new Player("jogador-1", "Jogador 1");
    private static final String HOME = "pi-teresina";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private WorldService worldService;

    @Autowired
    private WorldPlayerRepository players;

    @Autowired
    private com.warzation.domain.world.WorldCountryRepository countries;

    @Autowired
    private TransactionTemplate transactions;

    @Autowired
    private MutableClock clock;

    private String worldId;

    @BeforeEach
    void joinAWorldWithMoneyAndResources() {
        clock.set(ClockTestSupport.T0);
        String previous = worldService.account(PLAYER).activeWorldId();
        if (previous != null) {
            worldService.leave(PLAYER, UUID.randomUUID(), previous);
        }
        worldId = worldService.create(PLAYER, UUID.randomUUID(), "nordeste-teste", "Mundo dos prédios").world().id();
        worldService.join(PLAYER, UUID.randomUUID(), worldId, "PI");
        transactions.executeWithoutResult(status -> {
            var me = players.findById(new WorldPlayerKey(worldId, PLAYER.id())).orElseThrow();
            ReflectionTestUtils.setField(me, "money", 300_000L);
            me.store(Resource.OURO, 1_000);
            me.store(Resource.COURO, 500);
            me.store(Resource.TRM, 1_000);
            me.store(Resource.PETROLEO, 500);
            // Constrói e aprova carreira quem tem cargo: aqui, o chefe de Estado do Piauí.
            countries.findById(new com.warzation.domain.world.WorldKey(worldId, "PI")).orElseThrow()
                    .setHead(PLAYER.id());
        });
    }

    @Test
    void provinceStartsEmptyAndShowsTheNextPrice() throws Exception {
        mockMvc.perform(get("/api/v1/worlds/{w}/provinces/{p}", worldId, HOME))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.buildings[0].type", equalTo("ESCOLA")))
                .andExpect(jsonPath("$.buildings[0].index", equalTo("0")))
                .andExpect(jsonPath("$.buildings[0].count", equalTo(0)))
                .andExpect(jsonPath("$.buildings[0].nextMoney", equalTo(100_000)))
                .andExpect(jsonPath("$.buildings[0].nextResources.OURO", equalTo(440)))
                .andExpect(jsonPath("$.treasury.money", equalTo(0)))
                // Bônus da região vindo do cenário (dados reais, ver BONUS_DA_REGIAO.md).
                .andExpect(jsonPath("$.factoryBonus.DIAMANTE", equalTo(10)))
                .andExpect(jsonPath("$.factoryBonus.COURO", equalTo(6)));
    }

    @Test
    void donationsFillTheTreasuryAndOnlyCitizensBuild() throws Exception {
        UUID donation = UUID.randomUUID();
        command(donation, "/provinces/" + HOME + "/donate",
                Map.of("money", 250_000, "ouro", 1_000, "couro", 500, "trm", 1_000, "petroleo", 500))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.province.treasury.money", equalTo(250_000)))
                .andExpect(jsonPath("$.province.treasury.ouro", equalTo(1_000)))
                .andExpect(jsonPath("$.player.money", equalTo(50_000)))
                .andExpect(jsonPath("$.player.warehouse.ouro", equalTo(0)));
        // Reenvio não doa de novo.
        command(donation, "/provinces/" + HOME + "/donate",
                Map.of("money", 250_000, "ouro", 1_000, "couro", 500, "trm", 1_000, "petroleo", 500))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", equalTo("DUPLICATE")))
                .andExpect(jsonPath("$.player.money", equalTo(50_000)));
        command(UUID.randomUUID(), "/provinces/" + HOME + "/donate", Map.of("ouro", 1))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_ENOUGH_RESOURCES")));
        command(UUID.randomUUID(), "/provinces/" + HOME + "/donate", Map.of("money", -1))
                .andExpect(status().isBadRequest());

        // No Ceará o jogador não tem cargo.
        command(UUID.randomUUID(), "/provinces/ce-fortaleza/build", Map.of("type", "HOSPITAL", "count", 1))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code", equalTo("NOT_A_BUILDER")));
        command(UUID.randomUUID(), "/provinces/" + HOME + "/build", Map.of("type", "HOSPITAL", "count", 101))
                .andExpect(status().isBadRequest());
        command(UUID.randomUUID(), "/provinces/" + HOME + "/build", Map.of("type", "HOSPITAL", "count", 3))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_ENOUGH_TREASURY")));

        // Um hospital: o tesouro paga, a província vira a 1ª do mundo (10+) e o HP sobe 7 por intervalo.
        command(UUID.randomUUID(), "/provinces/" + HOME + "/build", Map.of("type", "HOSPITAL", "count", 1))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.province.buildings[3].type", equalTo("HOSPITAL")))
                .andExpect(jsonPath("$.province.buildings[3].count", equalTo(1)))
                .andExpect(jsonPath("$.province.buildings[3].index", equalTo("10+")))
                .andExpect(jsonPath("$.province.treasury.money", equalTo(140_000)))
                .andExpect(jsonPath("$.province.treasury.ouro", equalTo(560)))
                .andExpect(jsonPath("$.player.money", equalTo(50_000)))
                .andExpect(jsonPath("$.player.regen.perTick", equalTo(7)));
    }

    @Test
    void academicCareerUsesTheEducationIndexOfItsProvince() throws Exception {
        command(UUID.randomUUID(), "/provinces/" + HOME + "/donate",
                Map.of("money", 100_000, "ouro", 440, "couro", 400, "trm", 300)).andExpect(status().isCreated());
        command(UUID.randomUUID(), "/provinces/" + HOME + "/build", Map.of("type", "ESCOLA", "count", 1))
                .andExpect(status().isCreated());

        // O pedido espera a aprovação do chefe de Estado ou do Ministro da Educação.
        command(UUID.randomUUID(), "/me/academic", Map.of("provinceId", HOME)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.player.skills.academic").doesNotExist());
        command(UUID.randomUUID(), "/countries/PI/academic/" + PLAYER.id(), Map.of("approve", true))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.politics.academicRequests").isEmpty());
        command(UUID.randomUUID(), "/countries/PI/academic/" + PLAYER.id(), Map.of("approve", true))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NO_ACADEMIC_REQUEST")));

        // Carreira em Teresina (Educação 10+): −30% no tempo. Vale estando em outra província.
        mockMvc.perform(get("/api/v1/worlds/" + worldId + "/me").header("Authorization", TOKEN))
                .andExpect(jsonPath("$.skills.academic.province.id", equalTo(HOME)))
                .andExpect(jsonPath("$.skills.academic.educationIndex", equalTo("10+")))
                .andExpect(jsonPath("$.skills.academic.reductionBp", equalTo(3_000)))
                // 68 s × 0,7.
                .andExpect(jsonPath("$.skills.levels[2].nextSeconds", equalTo(47)));

        command(UUID.randomUUID(), "/me/academic", Map.of("provinceId", "nao-existe"))
                .andExpect(status().isNotFound());
        Map<String, Object> cancel = new HashMap<>();
        cancel.put("provinceId", null);
        command(UUID.randomUUID(), "/me/academic", cancel).andExpect(status().isCreated())
                .andExpect(jsonPath("$.player.skills.academic").doesNotExist())
                .andExpect(jsonPath("$.player.skills.levels[2].nextSeconds", equalTo(68)));
    }

    private ResultActions command(UUID commandId, String path, Map<String, Object> body) throws Exception {
        Map<String, Object> payload = new HashMap<>(body);
        payload.put("commandId", commandId.toString());
        return mockMvc.perform(post("/api/v1/worlds/" + worldId + path)
                .header("Authorization", TOKEN)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)));
    }
}
