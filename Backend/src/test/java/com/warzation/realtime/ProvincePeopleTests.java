package com.warzation.realtime;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.warzation.application.clock.ClockTestSupport;
import com.warzation.application.clock.ClockTestSupport.MutableClock;
import com.warzation.application.player.Player;
import com.warzation.application.world.WorldService;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** Página de província (Docs/06, T5): jogadores nela, partidos com sede e governador. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:provincepeople;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class ProvincePeopleTests {

    private static final Player P1 = new Player("jogador-1", "Jogador 1");
    private static final Player P2 = new Player("jogador-2", "Jogador 2");
    private static final Player P3 = new Player("jogador-3", "Jogador 3");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private WorldService worldService;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private MutableClock clock;

    private String worldId;

    @BeforeEach
    void world() {
        clock.set(ClockTestSupport.T0);
        for (Player player : List.of(P1, P2, P3)) {
            String previous = worldService.account(player).activeWorldId();
            if (previous != null) {
                worldService.leave(player, UUID.randomUUID(), previous);
            }
        }
        worldId = worldService.create(P1, UUID.randomUUID(), "nordeste-teste", "Mundo das províncias").world().id();
        worldService.join(P1, UUID.randomUUID(), worldId, "PI");
        worldService.join(P2, UUID.randomUUID(), worldId, "CE");
        worldService.join(P3, UUID.randomUUID(), worldId, "CE");
    }

    @Test
    void listsThePlayersThePartiesAndTheGovernorOfAProvince() throws Exception {
        jdbc.update("UPDATE world_players SET location_province_id = 'ce-sobral', level = 5"
                + " WHERE world_id = ? AND account_id = 'jogador-3'", worldId);
        jdbc.update("UPDATE world_players SET location_province_id = 'ce-sobral', level = 2"
                + " WHERE world_id = ? AND account_id = 'jogador-2'", worldId);
        jdbc.update("INSERT INTO province_governors (world_id, province_id, account_id, appointed_at)"
                + " VALUES (?, 'ce-sobral', 'jogador-3', ?)", worldId, OffsetDateTime.now(clock));
        jdbc.update("INSERT INTO parties (id, world_id, name, name_key, acronym, hq_province_id, open_access,"
                + " founded_at, treasury) VALUES ('p1', ?, 'Partido do Sertão', 'partido do sertão', 'PS',"
                + " 'ce-sobral', TRUE, ?, 0)", worldId, OffsetDateTime.now(clock));
        jdbc.update("UPDATE world_players SET party_id = 'p1' WHERE world_id = ? AND account_id = 'jogador-3'",
                worldId);

        mockMvc.perform(get("/api/v1/worlds/{id}/provinces/ce-sobral/people", worldId)
                        .header("Authorization", "Bearer token-de-teste-jogador-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.governor.name", equalTo("Jogador 3")))
                .andExpect(jsonPath("$.players[*].accountId", equalTo(List.of("jogador-3", "jogador-2"))))
                .andExpect(jsonPath("$.players[0].partyAcronym", equalTo("PS")))
                .andExpect(jsonPath("$.parties", hasSize(1)))
                .andExpect(jsonPath("$.parties[0].members", equalTo(1)));
        mockMvc.perform(get("/api/v1/worlds/{id}/provinces/nao-existe/people", worldId)
                        .header("Authorization", "Bearer token-de-teste-jogador-1"))
                .andExpect(status().isNotFound());
    }
}
