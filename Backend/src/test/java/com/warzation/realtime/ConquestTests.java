package com.warzation.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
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
 * Guerra de conquista (Docs/01, seção 9.3, parte 3b da Etapa A3): a lei
 * passa com o sim do chefe do governo, a preparação, a zona de guerra, o
 * ataque grátis e o de 100 HP, o lado fixo, e a conquista com prédios,
 * saque, governador e o fim do país que perde a última província.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:conquest;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class ConquestTests {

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
    void theAttackerWinsAndTakesTheProvince() throws Exception {
        propose(war("pi-parnaiba", "ce-fortaleza")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.targetProvinceId",
                        equalTo("o alvo precisa fazer fronteira com a província atacante")));
        bills(P1).andExpect(jsonPath("$.war[0].province.id", equalTo("pi-floriano")))
                .andExpect(jsonPath("$.war[0].targets[*].provinceId",
                        equalTo(List.of("ba-barreiras", "ba-salvador", "ce-juazeiro-do-norte", "ma-caxias",
                                "ma-imperatriz", "pe-petrolina"))));
        String law = open(propose(war("pi-parnaiba", "ce-sobral")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.bills.open[0].subject", equalTo("Parnaíba contra Sobral (Ceará)"))));
        // O sim do chefe de Estado passa na hora.
        command(P1, "/countries/PI/bills/" + law + "/vote", Map.of("approve", true)).andExpect(status().isCreated());
        wars(P1).andExpect(jsonPath("$.active", hasSize(1)))
                .andExpect(jsonPath("$.active[0].startsAt", equalTo("2026-11-16T12:30:00Z")))
                .andExpect(jsonPath("$.active[0].endsAt", equalTo("2026-11-17T12:30:00Z")));
        String warId = objectMapper.readTree(wars(P1).andReturn().getResponse().getContentAsString())
                .at("/active/0/id").asText();
        propose(war("pi-parnaiba", "ce-sobral")).andExpect(status().isBadRequest());

        attack(P1, warId, "ATAQUE").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("WAR_NOT_ACTIVE")));
        clock.advance(Duration.ofMinutes(30));
        attack(P1, warId, "ATAQUE").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_IN_WAR_ZONE")));
        moveTo(P1, "pi-parnaiba");
        moveTo(P3, "ce-sobral");

        // 200 infantarias + 100 caças = 600 de poder; o primeiro golpe da hora é grátis.
        attack(P1, warId, "ATAQUE").andExpect(status().isCreated())
                .andExpect(jsonPath("$.hit.damage", equalTo(600)))
                .andExpect(jsonPath("$.hit.free", equalTo(true)))
                .andExpect(jsonPath("$.hit.xp", equalTo(60)))
                .andExpect(jsonPath("$.wars.active[0].attackDamage", equalTo(600)))
                .andExpect(jsonPath("$.wars.active[0].mySide", equalTo("ATAQUE")));
        attack(P1, warId, "ATAQUE").andExpect(status().isCreated())
                .andExpect(jsonPath("$.hit.free", equalTo(false)));
        assertThat(players.findById(new WorldPlayerKey(worldId, P1.id())).orElseThrow().getHp()).isEqualTo(0);
        attack(P1, warId, "ATAQUE").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_ENOUGH_HP")));
        attack(P1, warId, "DEFESA").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("WAR_SIDE_LOCKED")));
        // Classe Militar: +20% de dano em toda guerra, depois do índice militar.
        transactions.executeWithoutResult(status -> ReflectionTestUtils.setField(
                players.findById(new WorldPlayerKey(worldId, P3.id())).orElseThrow(), "playerClass",
                PlayerClass.MILITAR));
        attack(P3, warId, "DEFESA").andExpect(status().isCreated())
                .andExpect(jsonPath("$.wars.active[0].defenseDamage", equalTo(720)));

        // Sala da guerra (Docs/06, T2): pódio, dano por partido, dano por hora e chat.
        // O segundo golpe perde tropas ao acaso (a semente usa o id da guerra): o dano do ataque vem da guerra.
        int attackDamage = objectMapper.readTree(wars(P1).andReturn().getResponse().getContentAsString())
                .at("/active/0/attackDamage").asInt();
        command(P2, "/wars/" + warId + "/chat", Map.of("body", "Segurem Sobral!")).andExpect(status().isCreated());
        command(P2, "/wars/" + warId + "/chat", Map.of("body", "De novo")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("CHAT_COOLDOWN")));
        mockMvc.perform(get("/api/v1/worlds/{w}/wars/{id}/room", worldId, warId)
                        .header("Authorization", TOKENS.get(P2.id())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fighters[*].accountId", equalTo(List.of(P1.id(), P3.id()))))
                .andExpect(jsonPath("$.fighters[0].damage", equalTo(attackDamage)))
                .andExpect(jsonPath("$.parties", hasSize(2)))
                .andExpect(jsonPath("$.parties[0].name", equalTo("Sem partido")))
                .andExpect(jsonPath("$.parties[0].side", equalTo("ATAQUE")))
                .andExpect(jsonPath("$.hours", hasSize(1)))
                .andExpect(jsonPath("$.hours[0].attack", equalTo(attackDamage)))
                .andExpect(jsonPath("$.hours[0].defense", equalTo(720)))
                .andExpect(jsonPath("$.chat.open", equalTo(true)))
                .andExpect(jsonPath("$.chat.messages[0].body", equalTo("Segurem Sobral!")))
                .andExpect(jsonPath("$.chat.messages[0].author.name", equalTo("Jogador 2")));

        // Denúncia (⚑): a própria mensagem não; a denunciada vai para o painel do admin, que apaga.
        String messageId = objectMapper.readTree(mockMvc.perform(get("/api/v1/worlds/{w}/wars/{id}/room", worldId,
                        warId).header("Authorization", TOKENS.get(P2.id()))).andReturn().getResponse()
                .getContentAsString()).at("/chat/messages/0/id").asText();
        command(P2, "/wars/" + warId + "/chat/" + messageId + "/report", Map.of())
                .andExpect(status().isBadRequest());
        command(P3, "/wars/" + warId + "/chat/" + messageId + "/report", Map.of()).andExpect(status().isOk())
                .andExpect(jsonPath("$.chat.messages[0].reportedByMe", equalTo(true)));
        command(P3, "/wars/" + warId + "/chat/" + messageId + "/report", Map.of()).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/admin/worlds/{w}/chat", worldId).header("X-Admin-Token", "token-de-teste-admin"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id", equalTo(messageId)))
                .andExpect(jsonPath("$[0].warId", equalTo(warId)))
                .andExpect(jsonPath("$[0].reports", equalTo(1)));
        mockMvc.perform(post("/api/v1/admin/worlds/{w}/chat/{m}/remove", worldId, messageId)
                        .header("X-Admin-Token", "token-de-teste-admin"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/worlds/{w}/wars/{id}/room", worldId, warId)
                        .header("Authorization", TOKENS.get(P2.id())))
                .andExpect(jsonPath("$.chat.messages", hasSize(0)));

        // Fim: 1200 contra 720. Sobral passa ao Piauí com metade dos prédios e 30% de saque em Parnaíba.
        long before = treasury("pi-parnaiba");
        clock.advance(Duration.ofHours(24));
        wars(P2).andExpect(jsonPath("$.active", hasSize(0)))
                .andExpect(jsonPath("$.recent[0].result", equalTo("ATAQUE")));
        assertThat(owner("ce-sobral")).isEqualTo("PI");
        // Vitória: quem lutou do lado que causou mais dano; quem perdeu não conta.
        mockMvc.perform(get("/api/v1/worlds/" + worldId + "/me").header("Authorization", TOKENS.get(P1.id())))
                .andExpect(jsonPath("$.honors.warWins", equalTo(1)));
        mockMvc.perform(get("/api/v1/worlds/" + worldId + "/me").header("Authorization", TOKENS.get(P3.id())))
                .andExpect(jsonPath("$.honors.warWins", equalTo(0)));
        assertThat(governors.findById(new ProvinceGovernor.Key(worldId, "ce-sobral"))).isEmpty();
        assertThat(jdbc.queryForObject("select building_escola + building_hospital from world_provinces"
                + " where world_id = ? and id = 'ce-sobral'", Integer.class, worldId)).isEqualTo(2);
        assertThat(treasury("pi-parnaiba") - before).isEqualTo(123_000);
        assertThat(countries.findById(new WorldKey(worldId, "CE")).orElseThrow().isExtinct()).isFalse();
    }

    @Test
    void losingTheLastProvinceEndsTheCountry() throws Exception {
        jdbc.update("update world_provinces set country_id = 'RN' where world_id = ?"
                + " and id in ('ce-fortaleza', 'ce-juazeiro-do-norte')", worldId);
        String law = open(propose(war("pi-teresina", "ce-sobral")).andExpect(status().isCreated()));
        command(P1, "/countries/PI/bills/" + law + "/vote", Map.of("approve", true)).andExpect(status().isCreated());
        String warId = objectMapper.readTree(wars(P1).andReturn().getResponse().getContentAsString())
                .at("/active/0/id").asText();
        clock.advance(Duration.ofMinutes(30));
        attack(P1, warId, "ATAQUE").andExpect(status().isCreated());
        clock.advance(Duration.ofHours(24));
        wars(P1).andExpect(jsonPath("$.recent[0].result", equalTo("ATAQUE")));
        assertThat(countries.findById(new WorldKey(worldId, "CE")).orElseThrow().isExtinct()).isTrue();
        assertThat(players.findById(new WorldPlayerKey(worldId, P2.id())).orElseThrow().getCitizenshipCountryId())
                .isEqualTo("PI");
        assertThat(players.findById(new WorldPlayerKey(worldId, P3.id())).orElseThrow().getCitizenshipCountryId())
                .isEqualTo("PI");
    }

    @Test
    void theForeignMinistersNoRejectsAtOnce() throws Exception {
        String law = open(propose(war("pi-parnaiba", "ce-sobral")).andExpect(status().isCreated()));
        command(P1, "/countries/PI/bills/" + law + "/vote", Map.of("approve", false)).andExpect(status().isCreated());
        bills(P1).andExpect(jsonPath("$.recent[0].status", equalTo("REJEITADO")));
        wars(P1).andExpect(jsonPath("$.active", hasSize(0)));
    }

    @Test
    void bothSidesSignACeasefireAndTheProvinceStays() throws Exception {
        String law = open(propose(war("pi-parnaiba", "ce-sobral")).andExpect(status().isCreated()));
        command(P1, "/countries/PI/bills/" + law + "/vote", Map.of("approve", true)).andExpect(status().isCreated());
        String warId = objectMapper.readTree(wars(P1).andReturn().getResponse().getContentAsString())
                .at("/active/0/id").asText();
        ceasefire(P1, warId, "PROPOR").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("CEASEFIRE_NOT_ALLOWED")));
        clock.advance(Duration.ofMinutes(30));
        // O governador não negocia; só chefe de Estado ou Relações Exteriores.
        ceasefire(P3, warId, "PROPOR").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code", equalTo("NOT_A_NEGOTIATOR")));
        ceasefire(P1, warId, "PROPOR").andExpect(status().isOk())
                .andExpect(jsonPath("$.active[0].ceasefireBy", equalTo("PI")))
                .andExpect(jsonPath("$.active[0].negotiatorFor", equalTo("PI")));
        ceasefire(P1, warId, "PROPOR").andExpect(status().isConflict());
        ceasefire(P1, warId, "ACEITAR").andExpect(status().isConflict());
        ceasefire(P2, warId, "RECUSAR").andExpect(status().isOk())
                .andExpect(jsonPath("$.active[0].ceasefireBy", nullValue()));
        ceasefire(P2, warId, "PROPOR").andExpect(status().isOk());
        ceasefire(P2, warId, "RETIRAR").andExpect(status().isOk());
        ceasefire(P2, warId, "PROPOR").andExpect(status().isOk());

        moveTo(P1, "pi-parnaiba");
        command(P1, "/wars/" + warId + "/auto", Map.of("side", "ATAQUE", "mode", "NORMAL"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.auto.warId", equalTo(warId)));
        ceasefire(P1, warId, "ACEITAR").andExpect(status().isOk())
                .andExpect(jsonPath("$.active", hasSize(0)))
                .andExpect(jsonPath("$.recent[0].result", equalTo("CESSAR_FOGO")))
                .andExpect(jsonPath("$.auto", nullValue()));
        assertThat(owner("ce-sobral")).isEqualTo("CE");
    }

    private ResultActions ceasefire(Player player, String warId, String action) throws Exception {
        return command(player, "/wars/" + warId + "/ceasefire", Map.of("action", action));
    }

    private static Map<String, Object> war(String from, String target) {
        return Map.of("kind", "AUTORIZACAO_DE_GUERRA", "title", "Guerra", "description", "Texto",
                "provinceId", from, "targetProvinceId", target);
    }

    private void moveTo(Player player, String provinceId) {
        jdbc.update("update world_players set location_province_id = ? where world_id = ? and account_id = ?",
                provinceId, worldId, player.id());
    }

    private String owner(String provinceId) {
        return provinces.findById(new WorldKey(worldId, provinceId)).orElseThrow().getCountryId();
    }

    private long treasury(String provinceId) {
        return provinces.findById(new WorldKey(worldId, provinceId)).orElseThrow().treasuryMoney();
    }

    private ResultActions wars(Player viewer) throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/{w}/wars", worldId)
                .header("Authorization", TOKENS.get(viewer.id())));
    }

    private ResultActions bills(Player viewer) throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/{w}/countries/PI/bills", worldId)
                .header("Authorization", TOKENS.get(viewer.id())));
    }

    private ResultActions attack(Player player, String warId, String side) throws Exception {
        return command(player, "/wars/" + warId + "/attack", Map.of("side", side));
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
