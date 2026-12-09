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

/** Leilão de diamantes e leilão de fábricas (Docs/01, seção 5.5, parte 4e da Etapa A4). */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:auction;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class AuctionTests {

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

    @BeforeEach
    void auctions() {
        clock.set(ClockTestSupport.T0);
        for (Player player : List.of(P1, P2, P3)) {
            String previous = worldService.account(player).activeWorldId();
            if (previous != null) {
                worldService.leave(player, UUID.randomUUID(), previous);
            }
        }
        worldId = worldService.create(P1, UUID.randomUUID(), "nordeste-teste", "Mundo dos leilões").world().id();
        for (Player player : List.of(P1, P2, P3)) {
            worldService.join(player, UUID.randomUUID(), worldId, "PI");
        }
        jdbc.update("update world_players set level = 70, money = 5000000, diamonds = 5000 where world_id = ?",
                worldId);
        set(P1, "diamonds", 0);
        set(P3, "level", 20);
    }

    @Test
    void theHourlyLotGoesToTheHighestBidAndOutbidMoneyComesBack() throws Exception {
        bidLot(P3, 1_000_000).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("AUCTION_NOT_ALLOWED")));
        bidLot(P1, 999_999).andExpect(status().isConflict());
        bidLot(P1, 1_000_000).andExpect(status().isCreated())
                .andExpect(jsonPath("$.auctions.lot.mine", equalTo(true)))
                .andExpect(jsonPath("$.auctions.lot.diamonds", equalTo(500)));
        assertThat(column(P1, "money")).isEqualTo(4_000_000);
        bidLot(P2, 1_000_000).andExpect(status().isConflict());
        bidLot(P2, 1_500_000).andExpect(status().isCreated());
        assertThat(column(P1, "money")).isEqualTo(5_000_000);
        assertThat(column(P2, "money")).isEqualTo(3_500_000);

        clock.advance(Duration.ofHours(1));
        view(P1).andExpect(jsonPath("$.last.price", equalTo(1_500_000)))
                .andExpect(jsonPath("$.last.winnerId", equalTo(P2.id())))
                .andExpect(jsonPath("$.lot.topBid", equalTo(0)));
        assertThat(column(P2, "diamonds")).isEqualTo(5_500);
        assertThat(column(P2, "money")).isEqualTo(3_500_000);
    }

    @Test
    void factoriesQueueOpenAtFifteenAndSellForDiamonds() throws Exception {
        // Abaixo do nível 50 não vai a leilão.
        factory("f1", P1, 49);
        factory("f2", P1, 100);
        list(P1, "f1").andExpect(status().isConflict());
        jdbc.update("update factories set level = 100 where id = 'f1'");
        list(P2, "f1").andExpect(status().isConflict());
        list(P1, "f1").andExpect(status().isCreated()).andExpect(jsonPath("$.auctions.queue", hasSize(1)))
                .andExpect(jsonPath("$.auctions.queue[0].minBid", equalTo(1_000)));
        list(P1, "f1").andExpect(status().isConflict());
        list(P1, "f2").andExpect(status().isCreated());
        String auction = objectMapper.readTree(view(P2).andReturn().getResponse().getContentAsString())
                .at("/queue/0/id").asText();
        bidFactory(P2, auction, 1_000).andExpect(status().isConflict());

        // Às 15:00 UTC as 2 primeiras da fila abrem por 24 horas.
        clock.advance(Duration.ofHours(3));
        view(P2).andExpect(jsonPath("$.open", hasSize(2))).andExpect(jsonPath("$.queue", hasSize(0)));
        bidFactory(P1, auction, 1_000).andExpect(status().isConflict());
        bidFactory(P3, auction, 1_000).andExpect(status().isConflict());
        bidFactory(P2, auction, 999).andExpect(status().isConflict());
        bidFactory(P2, auction, 1_000).andExpect(status().isCreated());
        assertThat(column(P2, "diamonds")).isEqualTo(4_000);
        set(P3, "level", 60);
        bidFactory(P3, auction, 1_099).andExpect(status().isConflict());
        bidFactory(P3, auction, 1_100).andExpect(status().isCreated());
        assertThat(column(P2, "diamonds")).isEqualTo(5_000);

        // Lance nos últimos 5 minutos estende o leilão em 5.
        clock.advance(Duration.ofHours(24).minusMinutes(2));
        bidFactory(P2, auction, 1_210).andExpect(status().isCreated())
                .andExpect(jsonPath("$.auctions.open[0].endsAt", equalTo("2026-11-17T15:05:00Z")));
        assertThat(column(P3, "diamonds")).isEqualTo(5_000);

        clock.advance(Duration.ofMinutes(10));
        view(P1).andExpect(jsonPath("$.open", hasSize(0)));
        assertThat(owner("f1")).isEqualTo(P2.id());
        assertThat(owner("f2")).isEqualTo(P1.id());
        assertThat(column(P1, "diamonds")).isEqualTo(1_210 - 60);
        assertThat(column(P2, "diamonds")).isEqualTo(5_000 - 1_210);
        list(P2, "f1").andExpect(status().isConflict());
        list(P1, "f2").andExpect(status().isCreated());
    }

    private void factory(String id, Player owner, int level) {
        jdbc.update("insert into factories (id, world_id, owner_account_id, province_id, factory_type, level,"
                + " wage_mode, wage_value, cash, created_at) values (?, ?, ?, 'pi-teresina', 'OURO', ?, 'FIXED', 0,"
                + " 0, ?)", id, worldId, owner.id(), level, clock.offsetNow());
    }

    private String owner(String factory) {
        return jdbc.queryForObject("select owner_account_id from factories where id = ?", String.class, factory);
    }

    private ResultActions view(Player player) throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/{w}/auctions", worldId).header("Authorization",
                TOKENS.get(player.id())));
    }

    private ResultActions bidLot(Player player, long amount) throws Exception {
        return command(player, "/auctions/diamonds/bid", Map.of("amount", amount));
    }

    private ResultActions list(Player player, String factory) throws Exception {
        return command(player, "/auctions/factories", Map.of("factoryId", factory));
    }

    private ResultActions bidFactory(Player player, String auction, int amount) throws Exception {
        return command(player, "/auctions/factories/" + auction + "/bid", Map.of("amount", amount));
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
