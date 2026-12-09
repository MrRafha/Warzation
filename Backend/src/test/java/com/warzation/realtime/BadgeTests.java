package com.warzation.realtime;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.warzation.application.clock.ClockTestSupport;
import com.warzation.application.clock.ClockTestSupport.MutableClock;
import com.warzation.application.player.Player;
import com.warzation.application.world.WorldService;
import com.warzation.domain.economy.FactoryRepository;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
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

/** Insígnias dadas sozinhas nas ações da wiki (Docs/01, seção 13.2). */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:badges;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class BadgeTests {

    private static final String TOKEN = "Bearer token-de-teste-jogador-1";
    private static final Player PLAYER = new Player("jogador-1", "Jogador 1");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private WorldService worldService;

    @Autowired
    private WorldPlayerRepository players;

    @Autowired
    private FactoryRepository factories;

    @Autowired
    private TransactionTemplate transactions;

    @Autowired
    private MutableClock clock;

    private String worldId;

    @BeforeEach
    void joinAWorld() {
        clock.set(ClockTestSupport.T0);
        String previous = worldService.account(PLAYER).activeWorldId();
        if (previous != null) {
            worldService.leave(PLAYER, UUID.randomUUID(), previous);
        }
        worldId = worldService.create(PLAYER, UUID.randomUUID(), "nordeste-teste", "Mundo das insígnias").world().id();
        worldService.join(PLAYER, UUID.randomUUID(), worldId, "PI");
    }

    @Test
    void badgesComeAloneInTheWikiActionsAndOnlyOnce() throws Exception {
        // Entrar no mundo com um país: Primeiro Passo e Cidadão.
        me().andExpect(jsonPath("$.honors.badges[*].badge", equalTo(List.of("PRIMEIRO_PASSO", "CIDADAO"))))
                .andExpect(jsonPath("$.honors.badges[0].category", equalTo("SOCIAL")))
                .andExpect(jsonPath("$.honors.warWins", equalTo(0)));

        // Nível e saldo só contam numa das ações: subir o nível sozinho não dá nada.
        update(me -> {
            ReflectionTestUtils.setField(me, "level", 10);
            ReflectionTestUtils.setField(me, "money", 1_010_000L);
        });
        me().andExpect(jsonPath("$.honors.badges", hasSize(2)));

        clock.advance(Duration.ofMinutes(1));
        // Abrir a fábrica: Empreendedor, Tenente, Major e Rico (o saldo fica em R$ 1.000.000).
        String factoryId = objectMapper.readTree(command("/factories",
                Map.of("type", "DIAMANTE", "wageMode", "PERCENT", "wageValue", 100, "name", "Fábrica do teste"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString())
                .at("/factory/id").asText();
        me().andExpect(jsonPath("$.honors.badges[*].badge", equalTo(List.of("PRIMEIRO_PASSO", "CIDADAO",
                "TENENTE", "MAJOR", "EMPREENDEDOR", "RICO"))));

        clock.advance(Duration.ofMinutes(1));
        // Trabalhar: Operário, uma vez só, mesmo trabalhando de novo.
        command("/factories/" + factoryId + "/job", Map.of()).andExpect(status().isCreated());
        command("/me/work", Map.of()).andExpect(status().isCreated());
        update(me -> ReflectionTestUtils.setField(me, "hp", 100));
        command("/me/work", Map.of()).andExpect(status().isCreated());
        me().andExpect(jsonPath("$.honors.badges", hasSize(7)))
                .andExpect(jsonPath("$.honors.badges[6].badge", equalTo("OPERARIO")))
                .andExpect(jsonPath("$.honors.badges[6].category", equalTo("ECONOMIA")));

        clock.advance(Duration.ofMinutes(1));
        // Subir a fábrica ao nível 10: Mestre de Fábrica.
        transactions.executeWithoutResult(status -> ReflectionTestUtils.setField(
                factories.findById(factoryId).orElseThrow(), "level", 9));
        transactions.executeWithoutResult(status -> ReflectionTestUtils.setField(
                factories.findById(factoryId).orElseThrow(), "xp", 900L));
        update(me -> ReflectionTestUtils.setField(me, "diamonds", 1_000));
        command("/factories/" + factoryId + "/upgrade", Map.of()).andExpect(status().isCreated());
        me().andExpect(jsonPath("$.honors.badges[7].badge", equalTo("MESTRE_DE_FABRICA")));
    }

    private void update(Consumer<WorldPlayer> change) {
        transactions.executeWithoutResult(status ->
                change.accept(players.findById(new WorldPlayerKey(worldId, PLAYER.id())).orElseThrow()));
    }

    private ResultActions me() throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/" + worldId + "/me").header("Authorization", TOKEN))
                .andExpect(status().isOk());
    }

    private ResultActions command(String path, Map<String, Object> body) throws Exception {
        Map<String, Object> payload = new HashMap<>(body);
        payload.put("commandId", UUID.randomUUID().toString());
        return mockMvc.perform(post("/api/v1/worlds/" + worldId + path)
                .header("Authorization", TOKEN)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)));
    }
}
