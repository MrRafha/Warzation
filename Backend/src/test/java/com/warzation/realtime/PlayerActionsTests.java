package com.warzation.realtime;

import static org.hamcrest.Matchers.equalTo;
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
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import java.time.Duration;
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

/** HP calculado na leitura, pílulas e viagem (Docs/01, seções 4.3 e 11), com relógio controlado. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:player-actions;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class PlayerActionsTests {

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
        worldId = worldService.create(PLAYER, UUID.randomUUID(), "nordeste-teste", "Mundo de teste").world().id();
        worldService.join(PLAYER, UUID.randomUUID(), worldId, "PI");
    }

    @Test
    void hpRegeneratesOnReadAndSurvivesBeingSettled() throws Exception {
        setHp(10, 3);
        clock.advance(Duration.ofMinutes(13));

        // Província sem hospital: índice de Saúde 0, 3 HP a cada 6 minutos.
        me().andExpect(jsonPath("$.hp", equalTo(16)))
                .andExpect(jsonPath("$.maxHp", equalTo(100)))
                .andExpect(jsonPath("$.regen.perTick", equalTo(3)))
                .andExpect(jsonPath("$.regen.tickSeconds", equalTo(360)))
                .andExpect(jsonPath("$.regen.nextAt", equalTo("2026-11-16T12:18:00Z")))
                .andExpect(jsonPath("$.regen.fullAt", equalTo("2026-11-16T15:00:00Z")))
                .andExpect(jsonPath("$.xpToNextLevel", equalTo(250)));

        // Usar uma pílula grava o HP; o minuto parcial não se perde.
        command("/me/pills", Map.of("amount", 1)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.player.hp", equalTo(17)))
                .andExpect(jsonPath("$.player.pills", equalTo(2)));
        clock.advance(Duration.ofMinutes(5));
        me().andExpect(jsonPath("$.hp", equalTo(20)));

        clock.advance(Duration.ofHours(10));
        me().andExpect(jsonPath("$.hp", equalTo(100)))
                .andExpect(jsonPath("$.regen.nextAt", nullValue()))
                .andExpect(jsonPath("$.regen.fullAt", nullValue()));
    }

    @Test
    void pillsRespectStockCooldownAndMissingHp() throws Exception {
        command("/me/pills", Map.of("amount", 1)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("HP_FULL")));

        setHp(50, 5);
        command("/me/pills", Map.of("amount", 6)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_ENOUGH_PILLS")));
        command("/me/pills", Map.of("amount", 0)).andExpect(status().isBadRequest());

        UUID first = UUID.randomUUID();
        command(first, "/me/pills", Map.of("amount", 2)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.player.hp", equalTo(52)))
                .andExpect(jsonPath("$.player.pillReadyAt", equalTo("2026-11-16T12:10:00Z")));

        // Reenvio não gasta de novo; mesmo commandId com outra quantidade é conflito.
        command(first, "/me/pills", Map.of("amount", 2)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status", equalTo("DUPLICATE")))
                .andExpect(jsonPath("$.player.pills", equalTo(3)));
        command(first, "/me/pills", Map.of("amount", 3)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("COMMAND_CONFLICT")));

        command("/me/pills", Map.of("amount", 1)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("PILL_COOLDOWN")));
        clock.advance(Duration.ofMinutes(10));
        // Em 10 minutos regeneraram 3 HP (um intervalo de 6 min); faltam 45.
        command("/me/pills", Map.of("amount", 46)).andExpect(status().isBadRequest());
        command("/me/pills", Map.of("amount", 3)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.player.hp", equalTo(58)))
                .andExpect(jsonPath("$.player.pills", equalTo(0)));
    }

    @Test
    void travelChargesAtDepartureAndMovesOnArrival() throws Exception {
        mockMvc.perform(get("/api/v1/worlds/" + worldId + "/me/travel").param("to", "ce-fortaleza")
                        .header("Authorization", TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from.id", equalTo("pi-teresina")))
                .andExpect(jsonPath("$.route[0].id", equalTo("pi-teresina")))
                .andExpect(jsonPath("$.route[2].id", equalTo("ce-fortaleza")))
                .andExpect(jsonPath("$.hops", equalTo(2)))
                .andExpect(jsonPath("$.cost", equalTo(400)))
                .andExpect(jsonPath("$.seconds", equalTo(1200)))
                .andExpect(jsonPath("$.affordable", equalTo(true)));

        command("/me/travel", Map.of("provinceId", "pi-teresina")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("ALREADY_THERE")));

        command("/me/travel", Map.of("provinceId", "ce-fortaleza")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.player.money", equalTo(4600)))
                .andExpect(jsonPath("$.player.location.id", equalTo("pi-teresina")))
                .andExpect(jsonPath("$.player.travel.to.id", equalTo("ce-fortaleza")))
                .andExpect(jsonPath("$.player.travel.arrivesAt", equalTo("2026-11-16T12:20:00Z")));

        command("/me/travel", Map.of("provinceId", "pi-parnaiba")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("ALREADY_TRAVELING")));

        clock.advance(Duration.ofMinutes(20));
        me().andExpect(jsonPath("$.location.id", equalTo("ce-fortaleza")))
                .andExpect(jsonPath("$.travel", nullValue()));
        mockMvc.perform(get("/api/v1/worlds/" + worldId + "/provinces/ce-fortaleza"))
                .andExpect(jsonPath("$.playersHere", equalTo(1)));
    }

    @Test
    void travelNeedsMoneyAndAKnownProvince() throws Exception {
        update(me -> ReflectionTestUtils.setField(me, "money", 100L));
        command("/me/travel", Map.of("provinceId", "pi-parnaiba")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_ENOUGH_MONEY")));
        command("/me/travel", Map.of("provinceId", "xx-nada")).andExpect(status().isNotFound());
        me().andExpect(jsonPath("$.money", equalTo(100)));
    }

    @Test
    void onlyActivePlayersAct() throws Exception {
        mockMvc.perform(post("/api/v1/worlds/" + worldId + "/me/pills")
                        .header("Authorization", "Bearer token-de-teste-jogador-2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("commandId", UUID.randomUUID().toString(), "amount", 1))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code", equalTo("NOT_IN_WORLD")));
    }

    private void setHp(int hp, int pills) {
        update(me -> {
            ReflectionTestUtils.setField(me, "hp", hp);
            ReflectionTestUtils.setField(me, "hpUpdatedAt", clock.offsetNow());
            me.addPills(pills);
        });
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
        return command(UUID.randomUUID(), path, body);
    }

    private ResultActions command(UUID commandId, String path, Map<String, Object> body) throws Exception {
        Map<String, Object> payload = new java.util.HashMap<>(body);
        payload.put("commandId", commandId.toString());
        return mockMvc.perform(post("/api/v1/worlds/" + worldId + path)
                .header("Authorization", TOKEN)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)));
    }
}
