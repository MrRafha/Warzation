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
import java.util.HashMap;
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

/** Habilidades com timer e passivas (Docs/01, seção 6), com relógio controlado. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:skills;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class SkillTests {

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
        worldId = worldService.create(PLAYER, UUID.randomUUID(), "nordeste-teste", "Mundo das habilidades").world().id();
        worldService.join(PLAYER, UUID.randomUUID(), worldId, "PI");
    }

    @Test
    void skillsStartAtOneAndShowTheNextLevel() throws Exception {
        // Nível 2: R$ 500 × 2; tempo 12 s × 2^2,511 ≈ 68 s de jogo.
        me().andExpect(jsonPath("$.skills.levels[2].skill", equalTo("CIENTISTA")))
                .andExpect(jsonPath("$.skills.levels[2].level", equalTo(1)))
                .andExpect(jsonPath("$.skills.levels[2].nextCost", equalTo(1_000)))
                .andExpect(jsonPath("$.skills.levels[2].nextSeconds", equalTo(68)))
                .andExpect(jsonPath("$.skills.upgrade", nullValue()))
                .andExpect(jsonPath("$.skills.passives.points", equalTo(1)))
                .andExpect(jsonPath("$.skills.passives.max.VOO_RAPIDO", equalTo(25)));
    }

    @Test
    void oneUpgradeAtATimeFinishingAtTheSavedTime() throws Exception {
        UUID first = UUID.randomUUID();
        command(first, "/me/skills/upgrade", Map.of("skill", "CIENTISTA")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.player.money", equalTo(4_000)))
                .andExpect(jsonPath("$.player.skills.upgrade.skill", equalTo("CIENTISTA")))
                .andExpect(jsonPath("$.player.skills.upgrade.toLevel", equalTo(2)))
                .andExpect(jsonPath("$.player.skills.upgrade.endsAt", equalTo("2026-11-16T12:01:08Z")));

        // Reenvio não cobra de novo; mesmo commandId com outra habilidade é conflito.
        command(first, "/me/skills/upgrade", Map.of("skill", "CIENTISTA")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status", equalTo("DUPLICATE")))
                .andExpect(jsonPath("$.player.money", equalTo(4_000)));
        command(first, "/me/skills/upgrade", Map.of("skill", "QUARTEL")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("COMMAND_CONFLICT")));
        command(UUID.randomUUID(), "/me/skills/upgrade", Map.of("skill", "QUARTEL")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("ALREADY_UPGRADING")));

        clock.advance(Duration.ofSeconds(67));
        me().andExpect(jsonPath("$.skills.levels[2].level", equalTo(1)));
        clock.advance(Duration.ofSeconds(1));
        me().andExpect(jsonPath("$.skills.levels[2].level", equalTo(2)))
                .andExpect(jsonPath("$.skills.upgrade", nullValue()))
                // Cientista 2: armazém por recurso (8.000 + 2.000) × 1,01.
                .andExpect(jsonPath("$.warehouse.capacity", equalTo(10_100)));

        // A próxima começa só depois de terminar a anterior, e o nível gravado sobe na ação.
        command(UUID.randomUUID(), "/me/skills/upgrade", Map.of("skill", "CIENTISTA")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.player.skills.upgrade.toLevel", equalTo(3)))
                .andExpect(jsonPath("$.player.money", equalTo(2_500)));
    }

    @Test
    void upgradeNeedsMoneyAndStopsAtTheMaximum() throws Exception {
        update(me -> ReflectionTestUtils.setField(me, "money", 999L));
        command(UUID.randomUUID(), "/me/skills/upgrade", Map.of("skill", "SUPRIMENTO")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_ENOUGH_MONEY")));

        update(me -> ReflectionTestUtils.setField(me, "skillSuprimento", 999));
        me().andExpect(jsonPath("$.skills.levels[3].nextCost", nullValue()));
        command(UUID.randomUUID(), "/me/skills/upgrade", Map.of("skill", "SUPRIMENTO")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("MAX_LEVEL")));
        command(UUID.randomUUID(), "/me/skills/upgrade", Map.of("skill", "INEXISTENTE"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void passivesUseOnePointPerLevelAndResetForFree() throws Exception {
        command(UUID.randomUUID(), "/me/passives", passives(0, 0, 2, 0)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_ENOUGH_PASSIVE_POINTS")));

        update(me -> ReflectionTestUtils.setField(me, "level", 30));
        command(UUID.randomUUID(), "/me/passives", passives(0, 0, 26, 0)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.vooRapido").exists());
        command(UUID.randomUUID(), "/me/passives", passives(0, 0, 25, 5)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.player.skills.passives.used", equalTo(30)))
                .andExpect(jsonPath("$.player.skills.passives.values.ARMAZEM_GRANDE", equalTo(5)))
                // Nível 30: (8.000 + 60.000) × (1 + Armazém Grande 5% + Cientista 1 0,5%).
                .andExpect(jsonPath("$.player.warehouse.capacity", equalTo(71_740)));

        // Voo Rápido 25 (provisório: −2% por ponto) corta 50% do tempo de viagem.
        mockMvc.perform(get("/api/v1/worlds/" + worldId + "/me/travel").param("to", "pi-parnaiba")
                        .header("Authorization", TOKEN))
                .andExpect(jsonPath("$.seconds", equalTo(300)));

        // Resetar é grátis: o dinheiro não muda.
        command(UUID.randomUUID(), "/me/passives", passives(0, 0, 0, 0)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.player.skills.passives.used", equalTo(0)))
                .andExpect(jsonPath("$.player.money", equalTo(5_000)));
    }

    @Test
    void theClassGivesItsStartBonusOnceAndLocksForSevenDays() throws Exception {
        me().andExpect(jsonPath("$.skills.playerClass.current", nullValue()))
                .andExpect(jsonPath("$.skills.playerClass.available",
                        equalTo(java.util.List.of("MILITAR", "BUROCRACIA", "ACADEMICO"))));
        command(UUID.randomUUID(), "/me/class", Map.of("playerClass", "REBELDE")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("CLASS_NOT_AVAILABLE")));

        // Acadêmico: +50 em Cientista, nível 5 e −10% no tempo (68 s viram 61 s).
        UUID first = UUID.randomUUID();
        command(first, "/me/class", Map.of("playerClass", "ACADEMICO")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.player.level", equalTo(5)))
                .andExpect(jsonPath("$.player.skills.levels[2].level", equalTo(51)))
                .andExpect(jsonPath("$.player.skills.levels[0].nextSeconds", equalTo(61)))
                .andExpect(jsonPath("$.player.skills.playerClass.current", equalTo("ACADEMICO")))
                .andExpect(jsonPath("$.player.skills.playerClass.lockedUntil", equalTo("2026-11-23T12:00:00Z")))
                .andExpect(jsonPath("$.player.skills.playerClass.available", equalTo(java.util.List.of())));
        command(first, "/me/class", Map.of("playerClass", "ACADEMICO")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status", equalTo("DUPLICATE")));
        command(UUID.randomUUID(), "/me/class", Map.of("playerClass", "MILITAR")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("CLASS_LOCKED")));

        // Depois de 7 dias troca, sem novo bônus inicial; os +50 da primeira ficam.
        clock.advance(Duration.ofDays(7));
        me().andExpect(jsonPath("$.skills.playerClass.available",
                equalTo(java.util.List.of("MILITAR", "BUROCRACIA", "REBELDE"))));
        command(UUID.randomUUID(), "/me/class", Map.of("playerClass", "MILITAR")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.player.skills.levels[1].level", equalTo(1)))
                .andExpect(jsonPath("$.player.skills.levels[2].level", equalTo(51)))
                .andExpect(jsonPath("$.player.skills.levels[0].nextSeconds", equalTo(68)))
                .andExpect(jsonPath("$.player.skills.playerClass.current", equalTo("MILITAR")));
    }

    private static Map<String, Object> passives(int propaganda, int impostos, int vooRapido, int armazemGrande) {
        return Map.of("propaganda", propaganda, "impostos", impostos, "vooRapido", vooRapido,
                "armazemGrande", armazemGrande);
    }

    private void update(Consumer<WorldPlayer> change) {
        transactions.executeWithoutResult(status ->
                change.accept(players.findById(new WorldPlayerKey(worldId, PLAYER.id())).orElseThrow()));
    }

    private ResultActions me() throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/" + worldId + "/me").header("Authorization", TOKEN))
                .andExpect(status().isOk());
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
