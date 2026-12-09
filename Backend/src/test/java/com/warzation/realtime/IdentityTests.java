package com.warzation.realtime;

import static org.hamcrest.Matchers.equalTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.warzation.application.clock.ClockTestSupport;
import com.warzation.application.clock.ClockTestSupport.MutableClock;
import com.warzation.application.player.Player;
import com.warzation.application.world.WorldService;
import java.time.Duration;
import java.util.Base64;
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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** Nome e foto do jogador (pedido de 09/12/2026). */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:identity;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class IdentityTests {

    private static final Player P1 = new Player("jogador-1", "Jogador 1");
    private static final Player P2 = new Player("jogador-2", "Jogador 2");
    private static final String TOKEN_1 = "Bearer token-de-teste-jogador-1";

    /** Um PNG de 1×1 de verdade. */
    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==");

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
    void twoPlayers() {
        clock.set(ClockTestSupport.T0);
        jdbc.update("delete from account_photos");
        jdbc.update("update accounts set name = 'Jogador 1' where id = ?", P1.id());
        for (Player player : List.of(P1, P2)) {
            String previous = worldService.account(player).activeWorldId();
            if (previous != null) {
                worldService.leave(player, UUID.randomUUID(), previous);
            }
        }
        worldId = worldService.create(P1, UUID.randomUUID(), "nordeste-teste", "Mundo dos nomes").world().id();
        worldService.join(P1, UUID.randomUUID(), worldId, "PI");
        worldService.join(P2, UUID.randomUUID(), worldId, "CE");
    }

    @Test
    void renamingIsFreeBeforeTheClassAndCostsDiamondsAfter() throws Exception {
        // Boas-vindas, sem classe: de graça.
        post("/me/name", Map.of("name", "  Rafa   do Piauí ")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.player.name", equalTo("Rafa do Piauí")))
                .andExpect(jsonPath("$.player.diamonds", equalTo(0)));

        jdbc.update("update world_players set player_class = 'MILITAR', diamonds = 300 where world_id = ? and account_id = ?",
                worldId, P1.id());
        post("/me/name", Map.of("name", "Jogador 2")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NAME_TAKEN")));
        post("/me/name", Map.of("name", "ab")).andExpect(status().isBadRequest());
        post("/me/name", Map.of("name", "Rafa Nova")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.player.name", equalTo("Rafa Nova")))
                .andExpect(jsonPath("$.player.diamonds", equalTo(50)));
        // Sem os 250 diamantes, não troca.
        post("/me/name", Map.of("name", "Rafa Velha")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NOT_ENOUGH_DIAMONDS")));
        mockMvc.perform(get("/api/v1/worlds/{w}/players/{a}", worldId, P1.id()).header("Authorization", TOKEN_1))
                .andExpect(jsonPath("$.name", equalTo("Rafa Nova")));
    }

    @Test
    void thePhotoIsSavedServedAndChangesEveryTwoDays() throws Exception {
        mockMvc.perform(get("/api/v1/photos/{a}", P1.id())).andExpect(status().isNotFound());

        String dataUrl = "data:image/png;base64," + Base64.getEncoder().encodeToString(PNG);
        post("/me/photo", Map.of("image", dataUrl)).andExpect(status().isCreated());
        mockMvc.perform(get("/api/v1/photos/{a}", P1.id())).andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andExpect(content().bytes(PNG));

        post("/me/photo", Map.of("image", dataUrl)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("PHOTO_COOLDOWN")));
        clock.advance(Duration.ofHours(48));
        post("/me/photo", Map.of("image", dataUrl)).andExpect(status().isCreated());

        // Texto com cara de imagem não passa.
        clock.advance(Duration.ofHours(48));
        String fake = "data:image/png;base64," + Base64.getEncoder().encodeToString("nao sou png".getBytes());
        post("/me/photo", Map.of("image", fake)).andExpect(status().isBadRequest());
        post("/me/photo", Map.of("image", "https://exemplo.com/foto.png")).andExpect(status().isBadRequest());
    }

    private ResultActions post(String path, Map<String, Object> body) throws Exception {
        Map<String, Object> payload = new HashMap<>(body);
        payload.put("commandId", UUID.randomUUID().toString());
        return mockMvc.perform(MockMvcRequestBuilders.post("/api/v1/worlds/" + worldId + path)
                .header("Authorization", TOKEN_1)
                .contentType(MediaType.APPLICATION_JSON)
                .content(new ObjectMapper().writeValueAsString(payload)));
    }
}
