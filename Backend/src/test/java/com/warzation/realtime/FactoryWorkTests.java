package com.warzation.realtime;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.warzation.application.clock.ClockTestSupport;
import com.warzation.application.clock.ClockTestSupport.MutableClock;
import com.warzation.application.player.Player;
import com.warzation.application.world.WorldService;
import com.warzation.domain.economy.Factory;
import com.warzation.domain.economy.FactoryRepository;
import com.warzation.domain.economy.FactoryType;
import com.warzation.domain.economy.Resource;
import com.warzation.domain.economy.WageMode;
import com.warzation.domain.skill.PlayerClass;
import com.warzation.domain.world.WorldKey;
import com.warzation.domain.world.WorldPlayer;
import com.warzation.domain.world.WorldPlayerKey;
import com.warzation.domain.world.WorldPlayerRepository;
import com.warzation.domain.world.WorldProvinceRepository;
import com.warzation.domain.world.WorldRepository;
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

/** Fábricas, emprego e turno de trabalho (Docs/01, seção 5), com relógio controlado. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:factory-work;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class FactoryWorkTests {

    private static final Player OWNER = new Player("jogador-1", "Jogador 1");
    private static final Player WORKER = new Player("jogador-2", "Jogador 2");
    private static final Player FAR = new Player("jogador-3", "Jogador 3");
    private static final Map<String, String> TOKENS = Map.of(
            OWNER.id(), "Bearer token-de-teste-jogador-1",
            WORKER.id(), "Bearer token-de-teste-jogador-2",
            FAR.id(), "Bearer token-de-teste-jogador-3");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private WorldService worldService;

    @Autowired
    private WorldRepository worlds;

    @Autowired
    private WorldPlayerRepository players;

    @Autowired
    private WorldProvinceRepository provinces;

    @Autowired
    private FactoryRepository factories;

    @Autowired
    private com.warzation.domain.world.WorldCountryRepository countries;

    @Autowired
    private TransactionTemplate transactions;

    @Autowired
    private MutableClock clock;

    @Autowired
    private com.warzation.application.world.FactoryService factoryService;

    private String worldId;

    @BeforeEach
    void joinAWorld() {
        clock.set(ClockTestSupport.T0);
        for (Player player : List.of(OWNER, WORKER, FAR)) {
            String previous = worldService.account(player).activeWorldId();
            if (previous != null) {
                worldService.leave(player, UUID.randomUUID(), previous);
            }
        }
        worldId = worldService.create(OWNER, UUID.randomUUID(), "nordeste-teste", "Mundo das fábricas").world().id();
        worldService.join(OWNER, UUID.randomUUID(), worldId, "PI");
        worldService.join(WORKER, UUID.randomUUID(), worldId, "PI");
        worldService.join(FAR, UUID.randomUUID(), worldId, "BA");
    }

    @Test
    void buildingChargesTheCostAndChecksTheRequirements() throws Exception {
        command(OWNER, "/factories", build("DIAMANTE", "PERCENT", 100)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_ENOUGH_MONEY")));
        update(OWNER, me -> ReflectionTestUtils.setField(me, "money", 50_000L));
        command(OWNER, "/factories", build("COURO", "PERCENT", 50)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("SKILL_REQUIRED")));
        command(OWNER, "/factories", build("DIAMANTE", "PERCENT", 101)).andExpect(status().isBadRequest());

        UUID commandId = UUID.randomUUID();
        command(OWNER, commandId, "/factories", build("DIAMANTE", "PERCENT", 100)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.player.money", equalTo(40_000)))
                .andExpect(jsonPath("$.factory.id", equalTo(commandId.toString())))
                .andExpect(jsonPath("$.factory.type", equalTo("DIAMANTE")))
                .andExpect(jsonPath("$.factory.resource", nullValue()))
                .andExpect(jsonPath("$.factory.province.id", equalTo("pi-teresina")))
                .andExpect(jsonPath("$.factory.owner.name", equalTo("Jogador 1")))
                .andExpect(jsonPath("$.factory.level", equalTo(1)))
                .andExpect(jsonPath("$.factory.slots", equalTo(4)))
                .andExpect(jsonPath("$.factory.upgradeDiamonds", equalTo(10)));
        command(OWNER, commandId, "/factories", build("DIAMANTE", "PERCENT", 100)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status", equalTo("DUPLICATE")))
                .andExpect(jsonPath("$.factory.id", equalTo(commandId.toString())))
                .andExpect(jsonPath("$.player.money", equalTo(40_000)));

        // A fábrica do Estado da província vem primeiro.
        mockMvc.perform(get("/api/v1/worlds/{w}/factories", worldId).param("province", "pi-teresina"))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].state", equalTo(true)))
                .andExpect(jsonPath("$[1].id", equalTo(commandId.toString())));
        mockMvc.perform(get("/api/v1/worlds/{w}/me/factories", worldId).header("Authorization", TOKENS.get(OWNER.id())))
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void workingAtADiamondFactoryPaysByPercentOrFixedWage() throws Exception {
        String factoryId = diamondFactory();

        command(FAR, "/factories/" + factoryId + "/job", Map.of()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_AT_FACTORY")));
        command(WORKER, "/me/work", Map.of()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NO_JOB")));
        command(WORKER, "/factories/" + factoryId + "/job", Map.of()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.player.job.factoryId", equalTo(factoryId)))
                .andExpect(jsonPath("$.factory.workers", equalTo(1)));
        command(WORKER, "/factories/" + factoryId + "/job", Map.of()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("ALREADY_EMPLOYED")));

        // 100% para quem trabalha: base R$ 1.293 da fábrica nível 1 + Cientista 1 (0,25%, R$ 3)
        // + região de Teresina para diamante (10%, R$ 129).
        // Os 20 diamantes vão sempre para quem trabalha e saem da cota diária da província.
        UUID turn = UUID.randomUUID();
        command(WORKER, turn, "/me/work", Map.of()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.work.unit", equalTo("MONEY")))
                .andExpect(jsonPath("$.work.produced", equalTo(1_425)))
                .andExpect(jsonPath("$.work.workerShare", equalTo(1_425)))
                .andExpect(jsonPath("$.work.ownerShare", equalTo(0)))
                .andExpect(jsonPath("$.work.diamonds", equalTo(20)))
                .andExpect(jsonPath("$.work.quotaLeft", equalTo(1_680)))
                .andExpect(jsonPath("$.player.diamonds", equalTo(20)))
                .andExpect(jsonPath("$.player.money", equalTo(6_425)))
                .andExpect(jsonPath("$.player.hp", equalTo(0)))
                // Fábrica nível 1: (50 + 5) × 0,3 = 16,5, arredondado para 17.
                .andExpect(jsonPath("$.player.xp", equalTo(17)));
        command(WORKER, turn, "/me/work", Map.of()).andExpect(status().isOk())
                .andExpect(jsonPath("$.status", equalTo("DUPLICATE")))
                .andExpect(jsonPath("$.player.money", equalTo(6_425)))
                .andExpect(jsonPath("$.player.diamonds", equalTo(20)))
                .andExpect(jsonPath("$.work", nullValue()));
        command(WORKER, "/me/work", Map.of()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_ENOUGH_HP")));

        // Salário fixo sai do caixa; a renda inteira vai para o dono.
        command(WORKER, "/factories/" + factoryId + "/wage", Map.of("mode", "FIXED", "value", 500))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code", equalTo("NOT_FACTORY_OWNER")));
        command(OWNER, "/factories/" + factoryId + "/wage", Map.of("mode", "FIXED", "value", 500))
                .andExpect(status().isCreated());
        // 3 HP a cada 6 minutos sem hospital: 4 horas recuperam os 100.
        clock.advance(Duration.ofHours(4));
        command(WORKER, "/me/work", Map.of()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_ENOUGH_CASH")));
        command(OWNER, "/factories/" + factoryId + "/deposit", Map.of("amount", 1_000)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.factory.cash", equalTo(1_000)))
                .andExpect(jsonPath("$.player.money", equalTo(9_000)));
        command(WORKER, "/me/work", Map.of()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.work.wagePaid", equalTo(500)))
                .andExpect(jsonPath("$.work.ownerShare", equalTo(1_425)))
                .andExpect(jsonPath("$.work.diamonds", equalTo(20)))
                .andExpect(jsonPath("$.player.diamonds", equalTo(40)))
                .andExpect(jsonPath("$.player.money", equalTo(6_925)))
                .andExpect(jsonPath("$.factory.cash", equalTo(500)));
        me(OWNER).andExpect(jsonPath("$.money", equalTo(10_425)))
                .andExpect(jsonPath("$.diamonds", equalTo(0)));

        command(OWNER, "/factories/" + factoryId + "/withdraw", Map.of("amount", 600)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_ENOUGH_CASH")));
        command(OWNER, "/factories/" + factoryId + "/withdraw", Map.of("amount", 500)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.player.money", equalTo(10_925)));

        command(WORKER, "/me/job/leave", Map.of()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.player.job", nullValue()))
                .andExpect(jsonPath("$.factory.workers", equalTo(0)));
    }

    @Test
    void factoriesHaveANameAnIconAndGainHalfTheWorkXp() throws Exception {
        update(OWNER, me -> ReflectionTestUtils.setField(me, "money", 20_000L));
        command(OWNER, "/factories", Map.of("type", "DIAMANTE", "wageMode", "PERCENT", "wageValue", 100))
                .andExpect(status().isBadRequest());
        command(OWNER, "/factories", Map.of("type", "DIAMANTE", "wageMode", "PERCENT", "wageValue", 100,
                "name", "ab")).andExpect(status().isBadRequest());
        JsonNode built = objectMapper.readTree(command(OWNER, "/factories", Map.of("type", "DIAMANTE",
                "wageMode", "PERCENT", "wageValue", 100, "name", "  Mina   do Rafa "))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.factory.name", equalTo("Mina do Rafa")))
                .andExpect(jsonPath("$.factory.named", equalTo(true)))
                .andExpect(jsonPath("$.factory.xp", equalTo(0)))
                .andExpect(jsonPath("$.factory.upgradeXp", equalTo(100)))
                .andReturn().getResponse().getContentAsString());
        String factoryId = built.path("factory").path("id").asText();

        // Quem trabalha (o dono também) dá metade do XP do turno para a fábrica.
        command(WORKER, "/factories/" + factoryId + "/job", Map.of()).andExpect(status().isCreated());
        JsonNode turn = objectMapper.readTree(command(WORKER, "/me/work", Map.of())
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        int gained = turn.path("work").path("xpGained").asInt();
        org.assertj.core.api.Assertions.assertThat(gained).isPositive();
        org.assertj.core.api.Assertions.assertThat(turn.path("factory").path("xp").asLong()).isEqualTo(gained / 2);

        command(OWNER, "/factories/" + factoryId + "/name", Map.of("name", "Mina Nova"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.factory.name", equalTo("Mina Nova")));
        command(WORKER, "/factories/" + factoryId + "/name", Map.of("name", "Roubada"))
                .andExpect(status().isForbidden());

        byte[] png = java.util.Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==");
        mockMvc.perform(get("/api/v1/factory-icons/{id}", factoryId)).andExpect(status().isNotFound());
        command(OWNER, "/factories/" + factoryId + "/icon", Map.of("image",
                "data:image/png;base64," + java.util.Base64.getEncoder().encodeToString(png)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.factory.iconVersion").isNumber());
        mockMvc.perform(get("/api/v1/factory-icons/{id}", factoryId)).andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().bytes(png));
        command(OWNER, "/factories/" + factoryId + "/icon", Map.of("image", "data:image/png;base64,AAAA"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void theStateFactoryPaysSeventyFivePercentAndTheRestGoesToTheTreasury() throws Exception {
        // Teresina: maior bônus da região é diamante (10%).
        JsonNode list = objectMapper.readTree(mockMvc.perform(get("/api/v1/worlds/{w}/factories", worldId)
                .param("province", "pi-teresina")).andReturn().getResponse().getContentAsString());
        org.assertj.core.api.Assertions.assertThat(list).hasSize(1);
        JsonNode state = list.get(0);
        org.assertj.core.api.Assertions.assertThat(state.path("state").asBoolean()).isTrue();
        org.assertj.core.api.Assertions.assertThat(state.path("type").asText()).isEqualTo("DIAMANTE");
        org.assertj.core.api.Assertions.assertThat(state.path("owner").isNull()).isTrue();
        org.assertj.core.api.Assertions.assertThat(state.path("wage").path("value").asInt()).isEqualTo(75);
        String factoryId = state.path("id").asText();

        // Sem dono: ninguém mexe no salário, no caixa ou no nível.
        command(OWNER, "/factories/" + factoryId + "/wage", Map.of("mode", "FIXED", "value", 500))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code", equalTo("NOT_FACTORY_OWNER")));
        command(OWNER, "/factories/" + factoryId + "/upgrade", Map.of())
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code", equalTo("NOT_FACTORY_OWNER")));

        long treasuryBefore = treasury("PI");
        command(WORKER, "/factories/" + factoryId + "/job", Map.of()).andExpect(status().isCreated());
        // Turno de R$ 1.425 (o mesmo da fábrica de jogador nível 1, sem imposto): 75% = R$ 1.068 para
        // quem trabalha, R$ 357 para o tesouro do Piauí. Sem diamantes.
        command(WORKER, "/me/work", Map.of()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.work.unit", equalTo("MONEY")))
                .andExpect(jsonPath("$.work.produced", equalTo(1_425)))
                .andExpect(jsonPath("$.work.workerShare", equalTo(1_068)))
                .andExpect(jsonPath("$.work.ownerShare", equalTo(357)))
                .andExpect(jsonPath("$.work.diamonds", equalTo(0)))
                .andExpect(jsonPath("$.player.diamonds", equalTo(0)))
                .andExpect(jsonPath("$.player.money", equalTo(6_068)))
                .andExpect(jsonPath("$.player.xp", equalTo(17)));
        org.assertj.core.api.Assertions.assertThat(treasury("PI") - treasuryBefore).isEqualTo(357);
    }

    @Test
    void theStateBuysWhatTheResourceStateFactoryProduces() throws Exception {
        // Imperatriz: maior bônus da região é couro (20%).
        update(FAR, me -> ReflectionTestUtils.setField(me, "locationProvinceId", "ma-imperatriz"));
        JsonNode state = objectMapper.readTree(mockMvc.perform(get("/api/v1/worlds/{w}/factories", worldId)
                .param("province", "ma-imperatriz")).andReturn().getResponse().getContentAsString()).get(0);
        org.assertj.core.api.Assertions.assertThat(state.path("type").asText()).isEqualTo("COURO");
        long treasuryBefore = treasury("MA");

        command(FAR, "/factories/" + state.path("id").asText() + "/job", Map.of()).andExpect(status().isCreated());
        // 10 unidades + 20% da região = 12 de couro, compradas a R$ 120: R$ 1.440, 75% = R$ 1.080.
        command(FAR, "/me/work", Map.of()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.work.unit", equalTo("MONEY")))
                .andExpect(jsonPath("$.work.produced", equalTo(1_440)))
                .andExpect(jsonPath("$.work.workerShare", equalTo(1_080)))
                .andExpect(jsonPath("$.work.ownerShare", equalTo(360)))
                .andExpect(jsonPath("$.work.quotaLeft", equalTo(1_688)))
                .andExpect(jsonPath("$.player.money", equalTo(6_080)));
        me(FAR).andExpect(jsonPath("$.warehouse.couro", equalTo(0)));
        org.assertj.core.api.Assertions.assertThat(treasury("MA") - treasuryBefore).isEqualTo(360);
    }

    private long treasury(String countryId) {
        return transactions.execute(status -> countries.findById(new WorldKey(worldId, countryId)).orElseThrow()
                .getTreasury());
    }

    @Test
    void upgradingCostsDiamondsAndFactoryXpAndOpensSlots() throws Exception {
        String factoryId = diamondFactory();
        // Sem experiência a fábrica não sobe, nem com diamantes.
        command(OWNER, "/factories/" + factoryId + "/upgrade", Map.of()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_ENOUGH_FACTORY_XP")));
        transactions.executeWithoutResult(status -> ReflectionTestUtils.setField(
                factories.findById(factoryId).orElseThrow(), "xp", 300L));
        command(OWNER, "/factories/" + factoryId + "/upgrade", Map.of()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_ENOUGH_DIAMONDS")));
        update(OWNER, me -> ReflectionTestUtils.setField(me, "diamonds", 30));
        command(OWNER, "/factories/" + factoryId + "/upgrade", Map.of()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.factory.level", equalTo(2)))
                .andExpect(jsonPath("$.factory.slots", equalTo(5)))
                .andExpect(jsonPath("$.factory.upgradeDiamonds", equalTo(20)))
                // Nível 1 → 2 gastou 100 de XP; o 2 → 3 pede 200.
                .andExpect(jsonPath("$.factory.xp", equalTo(200)))
                .andExpect(jsonPath("$.factory.upgradeXp", equalTo(200)))
                .andExpect(jsonPath("$.player.diamonds", equalTo(20)));
        command(OWNER, "/factories/" + factoryId + "/upgrade", Map.of()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.player.diamonds", equalTo(0)));
    }

    @Test
    void resourceFactoriesShareTheDailyProvinceQuota() throws Exception {
        String factoryId = transactions.execute(status -> factories.save(new Factory(UUID.randomUUID().toString(),
                worldId, OWNER.id(), "pi-teresina", FactoryType.COURO, WageMode.PERCENT, 50,
                clock.offsetNow())).getId());
        command(WORKER, "/factories/" + factoryId + "/job", Map.of()).andExpect(status().isCreated());

        command(WORKER, "/me/work", Map.of()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.work.unit", equalTo("COURO")))
                .andExpect(jsonPath("$.work.produced", equalTo(10)))
                .andExpect(jsonPath("$.work.workerShare", equalTo(5)))
                .andExpect(jsonPath("$.work.ownerShare", equalTo(5)))
                .andExpect(jsonPath("$.work.quotaLeft", equalTo(1_690)))
                .andExpect(jsonPath("$.player.warehouse.couro", equalTo(5)))
                // Por recurso: (8.000 + nível 1 × 2.000) × (1 + Cientista 1 × 0,5%).
                .andExpect(jsonPath("$.player.warehouse.capacity", equalTo(10_050)));
        me(OWNER).andExpect(jsonPath("$.warehouse.couro", equalTo(5)));

        // Sobram 4 na cota: o turno produz só isso; depois, ninguém produz até o dia virar.
        transactions.executeWithoutResult(status -> provinces.findById(new WorldKey(worldId, "pi-teresina"))
                .orElseThrow().consumeQuota(Resource.COURO, 0, 1_686));
        rest(WORKER);
        command(WORKER, "/me/work", Map.of()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.work.produced", equalTo(4)))
                .andExpect(jsonPath("$.work.quotaLeft", equalTo(0)));
        rest(WORKER);
        command(WORKER, "/me/work", Map.of()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("QUOTA_EXHAUSTED")));

        transactions.executeWithoutResult(status ->
                worlds.findById(worldId).orElseThrow().dayApplied(Duration.ofDays(1)));
        command(WORKER, "/me/work", Map.of()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.work.quotaLeft", equalTo(1_690)));

        // Outro recurso cheio não atrapalha: o armazém é por recurso.
        update(WORKER, me -> me.store(Resource.OURO, 10_050));
        rest(WORKER);
        command(WORKER, "/me/work", Map.of()).andExpect(status().isCreated());
        // Couro cheio: a parte de quem trabalha precisa caber.
        update(WORKER, me -> me.store(Resource.COURO, 10_050 - me.stock(Resource.COURO)));
        rest(WORKER);
        command(WORKER, "/me/work", Map.of()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("WAREHOUSE_FULL")));
    }

    @Test
    void bureaucracyAddsItsBonusLastOnTheWorkersShare() throws Exception {
        update(WORKER, me -> ReflectionTestUtils.setField(me, "playerClass", PlayerClass.BUROCRACIA));
        String factoryId = diamondFactory();
        command(OWNER, "/factories/" + factoryId + "/wage", Map.of("mode", "PERCENT", "value", 50))
                .andExpect(status().isCreated());
        command(WORKER, "/factories/" + factoryId + "/job", Map.of()).andExpect(status().isCreated());

        // Líquido R$ 1.425, metade de cada; +20% só sobre a parte de quem trabalha: 712 + 142.
        command(WORKER, "/me/work", Map.of()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.work.produced", equalTo(1_567)))
                .andExpect(jsonPath("$.work.workerShare", equalTo(854)))
                .andExpect(jsonPath("$.work.ownerShare", equalTo(713)))
                .andExpect(jsonPath("$.work.diamonds", equalTo(20)));

        // Salário fixo: o bônus fica com a fábrica (1.425 + 285 para o dono).
        command(OWNER, "/factories/" + factoryId + "/wage", Map.of("mode", "FIXED", "value", 500))
                .andExpect(status().isCreated());
        command(OWNER, "/factories/" + factoryId + "/deposit", Map.of("amount", 500)).andExpect(status().isCreated());
        rest(WORKER);
        command(WORKER, "/me/work", Map.of()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.work.wagePaid", equalTo(500)))
                .andExpect(jsonPath("$.work.ownerShare", equalTo(1_710)));

        // Recurso: +10% sobre a parte de quem trabalha (10 + 1), sem gastar a cota.
        String couro = transactions.execute(status -> factories.save(new Factory(UUID.randomUUID().toString(),
                worldId, OWNER.id(), "pi-teresina", FactoryType.COURO, WageMode.PERCENT, 100,
                clock.offsetNow())).getId());
        command(WORKER, "/me/job/leave", Map.of()).andExpect(status().isCreated());
        command(WORKER, "/factories/" + couro + "/job", Map.of()).andExpect(status().isCreated());
        rest(WORKER);
        command(WORKER, "/me/work", Map.of()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.work.produced", equalTo(11)))
                .andExpect(jsonPath("$.work.workerShare", equalTo(11)))
                .andExpect(jsonPath("$.work.quotaLeft", equalTo(1_690)));
    }

    @Test
    void autoWorkRunsATurnEveryTenMinutesSkipsWithoutHpAndStopsWithAReason() throws Exception {
        String factoryId = diamondFactory();
        command(WORKER, "/me/work/auto", Map.of()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NO_JOB")));
        command(WORKER, "/factories/" + factoryId + "/job", Map.of()).andExpect(status().isCreated());
        command(WORKER, "/me/work/auto", Map.of()).andExpect(status().isOk())
                .andExpect(jsonPath("$.active", equalTo(true)))
                .andExpect(jsonPath("$.turns", equalTo(0)))
                .andExpect(jsonPath("$.everyMinutes", equalTo(10)));

        // O tique do relógio: o primeiro turno sai na hora; sem HP, o seguinte é pulado.
        tick();
        me(WORKER).andExpect(jsonPath("$.money", equalTo(6_425))).andExpect(jsonPath("$.hp", equalTo(0)));
        clock.advance(Duration.ofMinutes(10));
        tick();
        autoWork(WORKER).andExpect(jsonPath("$.active", equalTo(true))).andExpect(jsonPath("$.turns", equalTo(1)));
        // 4 horas depois o HP voltou: mais um turno.
        clock.advance(Duration.ofHours(4));
        tick();
        autoWork(WORKER).andExpect(jsonPath("$.turns", equalTo(2)));
        me(WORKER).andExpect(jsonPath("$.money", equalTo(7_850)));

        // Salário fixo sem caixa: o automático para e diz por quê.
        command(OWNER, "/factories/" + factoryId + "/wage", Map.of("mode", "FIXED", "value", 500))
                .andExpect(status().isCreated());
        clock.advance(Duration.ofHours(4));
        tick();
        autoWork(WORKER).andExpect(jsonPath("$.active", equalTo(false)))
                .andExpect(jsonPath("$.stoppedBy", equalTo("NOT_ENOUGH_CASH")));

        // Ligado de novo e desligado à mão; depois de 24 horas ele para sozinho, sem motivo.
        command(WORKER, "/me/work/auto", Map.of()).andExpect(jsonPath("$.stoppedBy", nullValue()));
        command(WORKER, "/me/work/auto/stop", Map.of()).andExpect(jsonPath("$.active", equalTo(false)));
        command(WORKER, "/me/work/auto", Map.of()).andExpect(jsonPath("$.active", equalTo(true)));
        clock.advance(Duration.ofHours(25));
        tick();
        autoWork(WORKER).andExpect(jsonPath("$.active", equalTo(false)))
                .andExpect(jsonPath("$.stoppedBy", nullValue()));
    }

    private void tick() {
        for (var due : factoryService.dueAutoWork()) {
            factoryService.autoTurn(due.worldId(), due.accountId());
        }
    }

    private ResultActions autoWork(Player player) throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/" + worldId + "/me/work/auto")
                        .header("Authorization", TOKENS.get(player.id())))
                .andExpect(status().isOk());
    }

    @Test
    void theMoneyHistoryKeepsEachMoveWithItsReasonForFortyEightHours() throws Exception {
        String factoryId = diamondFactory();
        command(WORKER, "/factories/" + factoryId + "/job", Map.of()).andExpect(status().isCreated());
        command(WORKER, "/me/work", Map.of()).andExpect(status().isCreated());
        command(OWNER, "/factories/" + factoryId + "/deposit", Map.of("amount", 1_000)).andExpect(status().isCreated());

        history(WORKER).andExpect(jsonPath("$.balance", equalTo(6_425)))
                .andExpect(jsonPath("$.totalIn", equalTo(1_425)))
                .andExpect(jsonPath("$.totalOut", equalTo(0)))
                .andExpect(jsonPath("$.moves[0].reason", equalTo("TRABALHO")))
                .andExpect(jsonPath("$.moves[0].amount", equalTo(1_425)))
                .andExpect(jsonPath("$.moves[0].balance", equalTo(6_425)));
        long ownerMoney = objectMapper.readTree(me(OWNER).andReturn().getResponse().getContentAsString())
                .path("money").asLong();
        // Mais novo primeiro: o depósito no caixa, depois a construção da fábrica.
        history(OWNER).andExpect(jsonPath("$.moves[*].reason", equalTo(List.of("FABRICA", "FABRICA"))))
                .andExpect(jsonPath("$.moves[0].amount", equalTo(-1_000)))
                .andExpect(jsonPath("$.moves[0].balance", equalTo((int) ownerMoney)))
                .andExpect(jsonPath("$.moves[1].balance", equalTo((int) ownerMoney + 1_000)));

        // Depois de 48 horas some da tela.
        clock.advance(Duration.ofHours(49));
        history(WORKER).andExpect(jsonPath("$.moves", hasSize(0)));
    }

    private ResultActions history(Player player) throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/" + worldId + "/me/money-history")
                        .header("Authorization", TOKENS.get(player.id())))
                .andExpect(status().isOk());
    }

    @Test
    void workRequiresBeingAtTheFactoryProvince() throws Exception {
        String factoryId = diamondFactory();
        command(WORKER, "/factories/" + factoryId + "/job", Map.of()).andExpect(status().isCreated());
        command(WORKER, "/me/travel", Map.of("provinceId", "pi-parnaiba")).andExpect(status().isCreated());
        command(WORKER, "/me/work", Map.of()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("TRAVELING")));
        clock.advance(Duration.ofMinutes(10));
        command(WORKER, "/me/work", Map.of()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_AT_FACTORY")));
    }

    @Test
    void simultaneousTurnsNeverPassTheQuotaNorPayTwice() throws Exception {
        String factoryId = transactions.execute(status -> factories.save(new Factory(UUID.randomUUID().toString(),
                worldId, OWNER.id(), "pi-teresina", FactoryType.COURO, WageMode.PERCENT, 100,
                clock.offsetNow())).getId());
        command(WORKER, "/factories/" + factoryId + "/job", Map.of()).andExpect(status().isCreated());
        command(OWNER, "/factories/" + factoryId + "/job", Map.of()).andExpect(status().isCreated());
        transactions.executeWithoutResult(status -> provinces.findById(new WorldKey(worldId, "pi-teresina"))
                .orElseThrow().consumeQuota(Resource.COURO, 0, 1_685));

        // Quatro turnos ao mesmo tempo: dois de cada jogador (clique duplo) e só 15 de cota.
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(4);
        java.util.concurrent.CountDownLatch start = new java.util.concurrent.CountDownLatch(1);
        List<java.util.concurrent.Future<Boolean>> turns = new java.util.ArrayList<>();
        for (Player player : List.of(OWNER, WORKER, OWNER, WORKER)) {
            turns.add(pool.submit(() -> {
                start.await();
                try {
                    factoryService.work(player, UUID.randomUUID(), worldId);
                    return true;
                } catch (com.warzation.application.world.WorldRuleException refused) {
                    return false;
                }
            }));
        }
        start.countDown();
        int applied = 0;
        for (java.util.concurrent.Future<Boolean> turn : turns) {
            applied += turn.get(30, java.util.concurrent.TimeUnit.SECONDS) ? 1 : 0;
        }
        pool.shutdown();

        long produced = transactions.execute(status ->
                players.findById(new WorldPlayerKey(worldId, OWNER.id())).orElseThrow().stock(Resource.COURO)
                        + players.findById(new WorldPlayerKey(worldId, WORKER.id())).orElseThrow()
                                .stock(Resource.COURO));
        long used = transactions.execute(status -> provinces.findById(new WorldKey(worldId, "pi-teresina"))
                .orElseThrow().quotaUsed(Resource.COURO, 0));
        org.assertj.core.api.Assertions.assertThat(applied).isEqualTo(2);
        org.assertj.core.api.Assertions.assertThat(produced).isEqualTo(15);
        org.assertj.core.api.Assertions.assertThat(used).isEqualTo(1_700);
    }

    private String diamondFactory() throws Exception {
        update(OWNER, me -> ReflectionTestUtils.setField(me, "money", 20_000L));
        JsonNode result = objectMapper.readTree(command(OWNER, "/factories", build("DIAMANTE", "PERCENT", 100))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        return result.path("factory").path("id").asText();
    }

    /** HP cheio de novo sem esperar. */
    private void rest(Player player) {
        update(player, me -> {
            ReflectionTestUtils.setField(me, "hp", 100);
            ReflectionTestUtils.setField(me, "hpUpdatedAt", clock.offsetNow());
        });
    }

    private static Map<String, Object> build(String type, String mode, long value) {
        return Map.of("type", type, "wageMode", mode, "wageValue", value, "name", "Fábrica do teste");
    }

    private void update(Player player, Consumer<WorldPlayer> change) {
        transactions.executeWithoutResult(status ->
                change.accept(players.findById(new WorldPlayerKey(worldId, player.id())).orElseThrow()));
    }

    private ResultActions me(Player player) throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/" + worldId + "/me").header("Authorization", TOKENS.get(player.id())))
                .andExpect(status().isOk());
    }

    private ResultActions command(Player player, String path, Map<String, Object> body) throws Exception {
        return command(player, UUID.randomUUID(), path, body);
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
