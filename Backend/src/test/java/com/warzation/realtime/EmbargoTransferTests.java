package com.warzation.realtime;

import static org.assertj.core.api.Assertions.assertThat;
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
import com.warzation.domain.world.WorldCountryRepository;
import com.warzation.domain.world.WorldKey;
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
 * Embargo e transferência de dinheiro (Docs/01, seções 5.4 e 5.5, parte 4b da Etapa A4).
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:embargo;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class EmbargoTransferTests {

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
    private JdbcTemplate jdbc;

    @Autowired
    private MutableClock clock;

    @Autowired
    private WorldCountryRepository countries;

    @Autowired
    private TransactionTemplate transactions;

    private String worldId;

    /** O 1 tem couro para vender; o 2 tem dinheiro; o 3 tem pouco couro. */
    @BeforeEach
    void market() {
        clock.set(ClockTestSupport.T0);
        for (Player player : List.of(P1, P2, P3)) {
            String previous = worldService.account(player).activeWorldId();
            if (previous != null) {
                worldService.leave(player, UUID.randomUUID(), previous);
            }
        }
        worldId = worldService.create(P1, UUID.randomUUID(), "nordeste-teste", "Mundo do mercado").world().id();
        worldService.join(P1, UUID.randomUUID(), worldId, "PI");
        worldService.join(P2, UUID.randomUUID(), worldId, "CE");
        worldService.join(P3, UUID.randomUUID(), worldId, "CE");
        jdbc.update("update world_players set money = 0, stock_couro = 0, stock_trm = 0, stock_petroleo = 0,"
                + " stock_ouro = 0 where world_id = ?", worldId);
        set(P1, "stock_couro", 1000);
        set(P2, "money", 100_000);
        set(P3, "stock_couro", 100);
    }

    @Test
    void anEmbargoHidesTheSellersOffersFromTheTargetCountry() throws Exception {
        transactions.executeWithoutResult(status -> {
            countries.findById(new WorldKey(worldId, "PI")).orElseThrow().setHead(P1.id());
            countries.findById(new WorldKey(worldId, "CE")).orElseThrow().setHead(P2.id());
        });
        String offer = objectMapper.readTree(sell(P1, "COURO", 500, 10).andReturn().getResponse()
                .getContentAsString()).at("/market/myOffers/0/id").asText();
        market(P3).andExpect(jsonPath("$.offers", hasSize(1)));

        embargo(P3, "CE", "PI", "IMPOR").andExpect(status().isForbidden());
        embargo(P1, "PI", "PI", "IMPOR").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("EMBARGO_NOT_ALLOWED")));
        embargo(P1, "PI", "CE", "IMPOR").andExpect(status().isCreated())
                .andExpect(jsonPath("$.embargoes.imposed[0].countryId", equalTo("CE")))
                .andExpect(jsonPath("$.embargoes.canManage", equalTo(true)));
        embargo(P1, "PI", "CE", "IMPOR").andExpect(status().isConflict());
        mockMvc.perform(get("/api/v1/worlds/{w}/countries/CE/embargoes", worldId)
                .header("Authorization", TOKENS.get(P3.id())))
                .andExpect(jsonPath("$.received[0].countryId", equalTo("PI")))
                .andExpect(jsonPath("$.canManage", equalTo(false)))
                .andExpect(jsonPath("$.targets", hasSize(0)));

        // O embargado não vê nem compra; o preço do mercado continua contando o anúncio.
        market(P3).andExpect(jsonPath("$.offers", hasSize(0))).andExpect(jsonPath("$.price", equalTo(10)));
        buy(P2, offer, 10).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("MARKET_NOT_ALLOWED")));
        // Só quem impôs tira: o Ceará não tira o embargo do Piauí.
        embargo(P2, "CE", "PI", "TIRAR").andExpect(status().isConflict());
        embargo(P1, "PI", "CE", "TIRAR").andExpect(status().isCreated())
                .andExpect(jsonPath("$.embargoes.imposed", hasSize(0)));
        buy(P2, offer, 10).andExpect(status().isCreated());
    }

    @Test
    void moneyGoesFromPlayerToPlayerFromTheRulesLevel() throws Exception {
        send(P2, P3, 1000).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("TRANSFER_NOT_ALLOWED")));
        set(P2, "level", 5);
        send(P2, P3, 50).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.amount").exists());
        send(P2, P2, 1000).andExpect(status().isConflict());
        send(P2, P3, 200_000).andExpect(status().isConflict());
        send(P2, P3, 1000).andExpect(status().isCreated())
                .andExpect(jsonPath("$.transfers.money", equalTo(99_000)))
                .andExpect(jsonPath("$.transfers.history[0].sent", equalTo(true)))
                .andExpect(jsonPath("$.transfers.history[0].toName", equalTo("Jogador 3")));
        assertThat(column(P3, "money")).isEqualTo(1000);
        mockMvc.perform(get("/api/v1/worlds/{w}/me/transfers", worldId).header("Authorization", TOKENS.get(P3.id())))
                .andExpect(jsonPath("$.history[0].sent", equalTo(false)))
                .andExpect(jsonPath("$.problem", equalTo("envia dinheiro quem tem nível 5 ou mais")));
    }

    private ResultActions market(Player player) throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/{w}/market/COURO", worldId)
                .header("Authorization", TOKENS.get(player.id())));
    }

    private ResultActions embargo(Player player, String country, String target, String action) throws Exception {
        return command(player, "/countries/" + country + "/embargoes",
                Map.of("targetCountryId", target, "action", action));
    }

    private ResultActions send(Player from, Player to, long amount) throws Exception {
        return command(from, "/me/transfers", Map.of("toAccountId", to.id(), "amount", amount));
    }

    private ResultActions sell(Player player, String resource, long units, long price) throws Exception {
        return command(player, "/market/offers", Map.of("resource", resource, "units", units, "price", price));
    }

    private ResultActions buy(Player player, String offer, long units) throws Exception {
        return command(player, "/market/offers/" + offer + "/buy", Map.of("units", units));
    }

    private void set(Player player, String column, long value) {
        jdbc.update("update world_players set " + column + " = ? where world_id = ? and account_id = ?", value,
                worldId, player.id());
    }

    private long column(Player player, String column) {
        return jdbc.queryForObject("select " + column + " from world_players where world_id = ? and account_id = ?",
                Long.class, worldId, player.id());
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
