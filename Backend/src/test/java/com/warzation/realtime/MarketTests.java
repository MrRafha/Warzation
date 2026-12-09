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

/**
 * Mercado de recursos (Docs/01, seção 5.4, parte 4a da Etapa A4).
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:market;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class MarketTests {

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
    void anOfferIsBoughtInPartsWithoutSellingMoreThanExists() throws Exception {
        sell(P1, "COURO", 500, 0).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.price").exists());
        sell(P1, "COURO", 5000, 10).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("MARKET_NOT_ALLOWED")));
        String offer = objectMapper.readTree(sell(P1, "COURO", 500, 10).andExpect(status().isCreated())
                .andExpect(jsonPath("$.market.price", equalTo(10)))
                .andExpect(jsonPath("$.market.myOffers", hasSize(1)))
                .andExpect(jsonPath("$.market.stock.COURO", equalTo(500)))
                .andReturn().getResponse().getContentAsString()).at("/market/myOffers/0/id").asText();
        sell(P1, "COURO", 100, 10).andExpect(status().isConflict());
        buy(P1, offer, 1).andExpect(status().isConflict());

        buy(P2, offer, 200).andExpect(status().isCreated())
                .andExpect(jsonPath("$.market.offers[0].unitsLeft", equalTo(300)))
                .andExpect(jsonPath("$.market.money", equalTo(98_000)))
                .andExpect(jsonPath("$.market.stock.COURO", equalTo(200)));
        buy(P2, offer, 301).andExpect(status().isConflict());
        assertThat(column(P1, "money")).isEqualTo(2000);

        // O mais barato vem primeiro; o preço é a média ponderada pela quantidade: (5×100 + 10×300) / 400.
        sell(P3, "COURO", 100, 5).andExpect(status().isCreated())
                .andExpect(jsonPath("$.market.offers[0].price", equalTo(5)))
                .andExpect(jsonPath("$.market.price", equalTo(9)));
        buy(P2, offer, 300).andExpect(status().isCreated());
        buy(P2, offer, 1).andExpect(status().isConflict());
        assertThat(column(P1, "money")).isEqualTo(5000);
        // A província onde o vendedor está ganha 10% das vendas (R$ 5.000), em dinheiro novo.
        assertThat(jdbc.queryForObject("select p.treasury_money from world_provinces p join world_players w"
                + " on w.world_id = p.world_id and w.location_province_id = p.id"
                + " where w.world_id = ? and w.account_id = ?", Long.class, worldId, P1.id())).isEqualTo(500L);
        assertThat(column(P2, "stock_couro")).isEqualTo(500);
        assertThat(column(P1, "stock_couro")).isEqualTo(500);

        // Duas horas depois, o gráfico mostra a venda do intervalo.
        clock.advance(Duration.ofHours(2));
        chart(P1).andExpect(jsonPath("$.points", hasSize(2)))
                .andExpect(jsonPath("$.points[0].price", nullValue()))
                .andExpect(jsonPath("$.points[1].price", equalTo(5)))
                .andExpect(jsonPath("$.points[1].volume", equalTo(500)))
                .andExpect(jsonPath("$.points[1].trades", equalTo(2)))
                .andExpect(jsonPath("$.points[1].saleAverage", equalTo(10)));
    }

    @Test
    void cancelingReturnsTheRestAndTheCooldownHolds() throws Exception {
        String offer = objectMapper.readTree(sell(P1, "COURO", 500, 10).andReturn().getResponse()
                .getContentAsString()).at("/market/myOffers/0/id").asText();
        buy(P2, offer, 100).andExpect(status().isCreated());
        cancel(P2, offer).andExpect(status().isConflict());
        cancel(P1, offer).andExpect(status().isCreated())
                .andExpect(jsonPath("$.market.myOffers", hasSize(0)))
                .andExpect(jsonPath("$.market.myHistory[0].status", equalTo("CANCELADA")))
                .andExpect(jsonPath("$.market.stock.COURO", equalTo(900)))
                .andExpect(jsonPath("$.market.nextListingAt.COURO").exists());
        buy(P2, offer, 1).andExpect(status().isConflict());
        sell(P1, "COURO", 100, 10).andExpect(status().isConflict());
        clock.advance(Duration.ofMinutes(10));
        sell(P1, "COURO", 100, 10).andExpect(status().isCreated());

        // Sem espaço no armazém, a compra para.
        jdbc.update("update world_players set stock_trm = 90000 where world_id = ? and account_id = ?", worldId,
                P2.id());
        String trm = objectMapper.readTree(command(P2, "/market/offers/" + offer + "/buy", Map.of("units", 1))
                .andReturn().getResponse().getContentAsString()).at("/code").asText();
        assertThat(trm).isEqualTo("MARKET_NOT_ALLOWED");
    }

    private ResultActions sell(Player player, String resource, long units, long price) throws Exception {
        return command(player, "/market/offers", Map.of("resource", resource, "units", units, "price", price));
    }

    private ResultActions buy(Player player, String offer, long units) throws Exception {
        return command(player, "/market/offers/" + offer + "/buy", Map.of("units", units));
    }

    private ResultActions cancel(Player player, String offer) throws Exception {
        return command(player, "/market/offers/" + offer + "/cancel", Map.of());
    }

    private ResultActions chart(Player player) throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/{w}/market/COURO/chart", worldId)
                .header("Authorization", TOKENS.get(player.id())));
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
