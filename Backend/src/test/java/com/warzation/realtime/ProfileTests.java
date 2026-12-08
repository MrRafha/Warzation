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
import java.time.Duration;
import java.util.List;
import java.util.Map;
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
import org.springframework.test.web.servlet.ResultActions;

/** Perfil público de outro jogador e busca por nome (Docs/01, seção 13.3). */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:profiles;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class ProfileTests {

    private static final Player P1 = new Player("jogador-1", "Jogador 1");
    private static final Player P2 = new Player("jogador-2", "Jogador 2");
    private static final String TOKEN_1 = "Bearer token-de-teste-jogador-1";
    private static final String TOKEN_2 = "Bearer token-de-teste-jogador-2";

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
        for (Player player : List.of(P1, P2)) {
            String previous = worldService.account(player).activeWorldId();
            if (previous != null) {
                worldService.leave(player, UUID.randomUUID(), previous);
            }
        }
        worldId = worldService.create(P1, UUID.randomUUID(), "nordeste-teste", "Mundo dos perfis").world().id();
        worldService.join(P1, UUID.randomUUID(), worldId, "PI");
        worldService.join(P2, UUID.randomUUID(), worldId, "CE");
    }

    @Test
    void anotherPlayersProfileShowsTheWikiCardsButNotMoney() throws Exception {
        jdbc.update("update world_players set level = 12, xp = 40, player_class = 'MILITAR', skill_cientista = 30,"
                + " passive_voo_rapido = 4 where world_id = ? and account_id = ?", worldId, P2.id());
        jdbc.update("update world_countries set head_account_id = ? where world_id = ? and id = 'CE'", P2.id(),
                worldId);

        profile(P2.id()).andExpect(status().isOk())
                .andExpect(jsonPath("$.name", equalTo("Jogador 2")))
                .andExpect(jsonPath("$.self", equalTo(false)))
                .andExpect(jsonPath("$.playerClass", equalTo("MILITAR")))
                .andExpect(jsonPath("$.citizenship.name", equalTo("Ceará")))
                .andExpect(jsonPath("$.level", equalTo(12)))
                .andExpect(jsonPath("$.xp", equalTo(40)))
                // Mais XP que o jogador 1: primeiro no ranking.
                .andExpect(jsonPath("$.rank", equalTo(1)))
                .andExpect(jsonPath("$.offices[0].kind", equalTo("CHEFE_DE_ESTADO")))
                .andExpect(jsonPath("$.offices[0].country.id", equalTo("CE")))
                .andExpect(jsonPath("$.skills.CIENTISTA", equalTo(30)))
                .andExpect(jsonPath("$.passives.VOO_RAPIDO", equalTo(4)))
                .andExpect(jsonPath("$.war.wins", equalTo(0)))
                .andExpect(jsonPath("$.badges[*].badge", equalTo(List.of("PRIMEIRO_PASSO", "CIDADAO"))))
                // Saldo e diamantes só o próprio jogador vê.
                .andExpect(jsonPath("$.money").doesNotExist())
                .andExpect(jsonPath("$.diamonds").doesNotExist());
        profile(P1.id()).andExpect(jsonPath("$.self", equalTo(true)))
                .andExpect(jsonPath("$.rank", equalTo(2)));
        profile("ninguem").andExpect(status().isNotFound());
    }

    @Test
    void searchFindsActivePlayersByPartOfTheName() throws Exception {
        search("jogador").andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].name", equalTo("Jogador 1")));
        search("R 2").andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].accountId", equalTo(P2.id())))
                .andExpect(jsonPath("$[0].citizenship.id", equalTo("CE")));
        search("  ").andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void settingsBlockTelegramCrownAndHistories() throws Exception {
        // Configurações: biografia, Telegram sem o @ e a sigla do partido (sem partido, sem sigla).
        post(TOKEN_1, "/me/profile-settings", Map.of("bio", "Piauiense de fé", "telegram", "@meu_nome",
                "showPartyPrefix", true)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.profile.bio", equalTo("Piauiense de fé")))
                .andExpect(jsonPath("$.profile.telegram", equalTo("meu_nome")))
                .andExpect(jsonPath("$.profile.showPartyPrefix", equalTo(true)))
                .andExpect(jsonPath("$.profile.partyPrefix").doesNotExist());
        post(TOKEN_1, "/me/profile-settings", Map.of("telegram", "ab", "showPartyPrefix", false))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.telegram").exists());

        // Telegram: quem não cadastrou recebe a mensagem automática; quem cadastrou, não.
        post(TOKEN_1, "/players/" + P2.id() + "/telegram", Map.of()).andExpect(status().isCreated());
        org.assertj.core.api.Assertions.assertThat(jdbc.queryForObject("select count(*) from private_messages"
                + " where world_id = ? and recipient_account_id = ?", Integer.class, worldId, P2.id())).isEqualTo(1);
        post(TOKEN_2, "/players/" + P1.id() + "/telegram", Map.of()).andExpect(status().isBadRequest());

        // Bloqueio: o bloqueado não manda mensagem; desbloquear volta a deixar.
        post(TOKEN_2, "/players/" + P1.id() + "/block", Map.of("blocked", true)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.profile.blockedByMe", equalTo(true)));
        clock.advance(Duration.ofMinutes(5));
        post(TOKEN_1, "/messages", Map.of("toAccountId", P2.id(), "body", "Oi")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("BLOCKED")));
        post(TOKEN_2, "/players/" + P1.id() + "/block", Map.of("blocked", false)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.profile.blockedByMe", equalTo(false)));
        post(TOKEN_1, "/messages", Map.of("toAccountId", P2.id(), "body", "Oi")).andExpect(status().isCreated());

        // Coroa: monarca de um país em monarquia, com os dias desde a coroação.
        jdbc.update("update world_countries set government_form = 'MONARQUIA_CONSTITUCIONAL', head_account_id = ?,"
                + " crowned_at = ? where world_id = ? and id = 'CE'", P2.id(), clock.offsetNow().minusDays(3), worldId);
        profile(P2.id()).andExpect(jsonPath("$.king.country.id", equalTo("CE")))
                .andExpect(jsonPath("$.king.days", equalTo(3)));
        profile(P1.id()).andExpect(jsonPath("$.king").doesNotExist());

        // Doações: total e linhas, da mais nova à mais antiga.
        String province = jdbc.queryForObject("select location_province_id from world_players where world_id = ?"
                + " and account_id = ?", String.class, worldId, P1.id());
        post(TOKEN_1, "/provinces/" + province + "/donate", Map.of("money", 300)).andExpect(status().isCreated());
        post(TOKEN_1, "/provinces/" + province + "/donate", Map.of("money", 200)).andExpect(status().isCreated());
        history(P1.id(), "DOACOES").andExpect(jsonPath("$.total", equalTo(500)))
                .andExpect(jsonPath("$.lines", hasSize(2)))
                .andExpect(jsonPath("$.lines[0].money", equalTo(200)))
                .andExpect(jsonPath("$.lines[0].province.id", equalTo(province)));
        profile(P1.id()).andExpect(jsonPath("$.donated", equalTo(500)));
        history(P1.id(), "GUERRAS").andExpect(jsonPath("$.lines", hasSize(0)));
        history(P1.id(), "PARTIDOS").andExpect(jsonPath("$.lines", hasSize(0)));
        history(P1.id(), "INEXISTENTE").andExpect(status().isBadRequest());
    }

    private ResultActions post(String token, String path, Map<String, Object> body) throws Exception {
        Map<String, Object> payload = new java.util.HashMap<>(body);
        payload.put("commandId", UUID.randomUUID().toString());
        return mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .post("/api/v1/worlds/" + worldId + path).header("Authorization", token)
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content(new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(payload)));
    }

    private ResultActions history(String accountId, String kind) throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/{w}/players/{a}/history/{k}", worldId, accountId, kind)
                .header("Authorization", TOKEN_1));
    }

    private ResultActions profile(String accountId) throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/{w}/players/{a}", worldId, accountId)
                .header("Authorization", TOKEN_1));
    }

    private ResultActions search(String name) throws Exception {
        return mockMvc.perform(get("/api/v1/worlds/{w}/players", worldId).param("name", name)
                .header("Authorization", TOKEN_1)).andExpect(status().isOk());
    }
}
