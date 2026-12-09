package com.warzation.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.warzation.application.clock.ClockTestSupport;
import com.warzation.application.clock.ClockTestSupport.MutableClock;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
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

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:auth;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ClockTestSupport.class)
class AuthTests {

    private static final String ADMIN = "token-de-teste-admin";
    /** Senhas geradas a cada execução: nada fixo no repositório. */
    private static final String PASSWORD = "p" + UUID.randomUUID();
    private static final String WRONG = "w" + UUID.randomUUID();
    private static final String SHORT = PASSWORD.substring(0, 5);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private MutableClock clock;

    @Test
    void registerLoginAndLogout() throws Exception {
        String token = token(json(post("/api/v1/auth/register"),
                Map.of("acceptTerms", true, "name", "  Maria   Bonita ", "email", " Maria@Exemplo.com ", "password", PASSWORD))
                .andExpect(status().isCreated()));

        String accountId = me(token).andExpect(status().isOk())
                .andExpect(jsonPath("$.name", equalTo("Maria Bonita")))
                .andReturn().getResponse().getContentAsString();
        assertThat(jdbc.queryForObject("SELECT email FROM accounts WHERE name = 'Maria Bonita'", String.class))
                .isEqualTo("maria@exemplo.com");
        assertThat(jdbc.queryForObject("SELECT terms_version FROM accounts WHERE name = 'Maria Bonita'", String.class))
                .isEqualTo(com.warzation.application.account.AuthService.TERMS_VERSION);
        assertThat(jdbc.queryForObject("SELECT password_hash FROM accounts WHERE name = 'Maria Bonita'", String.class))
                .startsWith("$2").doesNotContain(PASSWORD);
        assertThat(accountId).doesNotContain(PASSWORD);

        String again = token(json(post("/api/v1/auth/login"), Map.of("email", "MARIA@exemplo.com", "password", PASSWORD))
                .andExpect(status().isOk()));
        assertThat(again).isNotEqualTo(token);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM account_sessions WHERE token_hash = ?", Integer.class,
                com.warzation.application.player.PlayerDirectory.hash(again))).isEqualTo(1);

        mockMvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer " + again))
                .andExpect(status().isNoContent());
        me(again).andExpect(status().isUnauthorized());
        me(token).andExpect(status().isOk());
    }

    @Test
    void rejectsBadInputAndRepeatedAccounts() throws Exception {
        json(post("/api/v1/auth/register"), Map.of("acceptTerms", true, "name", "Zé", "email", "ze@exemplo.com", "password", PASSWORD))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.name").exists());
        json(post("/api/v1/auth/register"), Map.of("acceptTerms", true, "name", "Zé Pequeno", "email", "sem-arroba", "password", PASSWORD))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.email").exists());
        json(post("/api/v1/auth/register"), Map.of("acceptTerms", true, "name", "Zé Pequeno", "email", "ze@exemplo.com", "password", SHORT))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.password").exists());
        // Sem aceitar os Termos e regras, não cria a conta.
        json(post("/api/v1/auth/register"), Map.of("name", "Zé Pequeno", "email", "ze@exemplo.com", "password", PASSWORD))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.acceptTerms").exists());
        json(post("/api/v1/auth/register"), Map.of("acceptTerms", false, "name", "Zé Pequeno", "email", "ze@exemplo.com",
                "password", PASSWORD)).andExpect(status().isBadRequest());

        json(post("/api/v1/auth/register"), Map.of("acceptTerms", true, "name", "Zé Pequeno", "email", "ze@exemplo.com", "password", PASSWORD))
                .andExpect(status().isCreated());
        json(post("/api/v1/auth/register"), Map.of("acceptTerms", true, "name", "Outro Nome", "email", "ZE@exemplo.com", "password", PASSWORD))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code", equalTo("EMAIL_TAKEN")));
        json(post("/api/v1/auth/register"), Map.of("acceptTerms", true, "name", "zé pequeno", "email", "outro@exemplo.com", "password", PASSWORD))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code", equalTo("NAME_TAKEN")));
    }

    @Test
    void wrongPasswordIsUnauthorizedAndLocksAfterFiveTries() throws Exception {
        json(post("/api/v1/auth/register"), Map.of("acceptTerms", true, "name", "Lampião", "email", "lampiao@exemplo.com", "password", PASSWORD))
                .andExpect(status().isCreated());
        json(post("/api/v1/auth/login"), Map.of("email", "ninguem@exemplo.com", "password", PASSWORD))
                .andExpect(status().isUnauthorized());
        for (int i = 0; i < 5; i++) {
            json(post("/api/v1/auth/login"), Map.of("email", "lampiao@exemplo.com", "password", WRONG))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message", equalTo("E-mail ou senha incorretos.")));
        }
        json(post("/api/v1/auth/login"), Map.of("email", "lampiao@exemplo.com", "password", PASSWORD))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));

        clock.set(clock.instant().plus(Duration.ofMinutes(16)));
        json(post("/api/v1/auth/login"), Map.of("email", "lampiao@exemplo.com", "password", PASSWORD))
                .andExpect(status().isOk());
    }

    @Test
    void sessionExpiresThirtyDaysAfterLastUse() throws Exception {
        String token = token(json(post("/api/v1/auth/register"),
                Map.of("acceptTerms", true, "name", "Dadá", "email", "dada@exemplo.com", "password", PASSWORD)).andExpect(status().isCreated()));
        clock.set(clock.instant().plus(Duration.ofDays(20)));
        me(token).andExpect(status().isOk());
        clock.set(clock.instant().plus(Duration.ofDays(20)));
        me(token).andExpect(status().isOk());
        clock.set(clock.instant().plus(Duration.ofDays(31)));
        me(token).andExpect(status().isUnauthorized());
    }

    @Test
    void forgotPasswordGoesToTheAdminWhoSetsATemporaryOne() throws Exception {
        String token = token(json(post("/api/v1/auth/register"),
                Map.of("acceptTerms", true, "name", "Corisco", "email", "corisco@exemplo.com", "password", PASSWORD)).andExpect(status().isCreated()));

        json(post("/api/v1/auth/forgot-password"), Map.of("email", "corisco@exemplo.com")).andExpect(status().isNoContent());
        json(post("/api/v1/auth/forgot-password"), Map.of("email", "corisco@exemplo.com")).andExpect(status().isNoContent());
        json(post("/api/v1/auth/forgot-password"), Map.of("email", "naoexiste@exemplo.com")).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/admin/password-requests").header("X-Admin-Token", "errado"))
                .andExpect(status().isUnauthorized());
        JsonNode requests = read(mockMvc.perform(get("/api/v1/admin/password-requests").header("X-Admin-Token", ADMIN))
                .andExpect(status().isOk()).andExpect(jsonPath("$[?(@.email == 'corisco@exemplo.com')]", hasSize(1))));
        String accountId = requests.findValue("accountId").asText();

        JsonNode credentials = read(json(post("/api/v1/admin/accounts/{id}/credentials", accountId).header("X-Admin-Token", ADMIN),
                Map.of()).andExpect(status().isOk()).andExpect(jsonPath("$.email", equalTo("corisco@exemplo.com"))));
        String temporary = credentials.get("password").asText();
        assertThat(temporary).hasSize(12);

        me(token).andExpect(status().isUnauthorized());
        json(post("/api/v1/auth/login"), Map.of("email", "corisco@exemplo.com", "password", PASSWORD))
                .andExpect(status().isUnauthorized());
        json(post("/api/v1/auth/login"), Map.of("email", "corisco@exemplo.com", "password", temporary))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/admin/password-requests").header("X-Admin-Token", ADMIN))
                .andExpect(jsonPath("$[?(@.email == 'corisco@exemplo.com')]", hasSize(0)));
    }

    @Test
    void adminLinksAnEmailToAnOldAccount() throws Exception {
        json(post("/api/v1/admin/accounts/{id}/credentials", "jogador-3").header("X-Admin-Token", ADMIN),
                Map.of("email", "jogador1@teste.local")).andExpect(status().isConflict());
        JsonNode credentials = read(json(post("/api/v1/admin/accounts/{id}/credentials", "jogador-3").header("X-Admin-Token", ADMIN),
                Map.of("email", "Tres@Exemplo.com")).andExpect(status().isOk()));
        json(post("/api/v1/admin/accounts/{id}/credentials", "nao-existe").header("X-Admin-Token", ADMIN),
                Map.of("email", "x@exemplo.com")).andExpect(status().isNotFound());

        String token = token(json(post("/api/v1/auth/login"),
                Map.of("email", "tres@exemplo.com", "password", credentials.get("password").asText())).andExpect(status().isOk()));
        me(token).andExpect(jsonPath("$.id", equalTo("jogador-3")));
        mockMvc.perform(get("/api/v1/admin/accounts").header("X-Admin-Token", ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == 'jogador-3')].hasPassword", hasItem(true)))
                .andExpect(jsonPath("$[*].passwordHash").doesNotExist());
    }

    private ResultActions me(String token) throws Exception {
        return mockMvc.perform(get("/api/v1/players/me").header("Authorization", "Bearer " + token));
    }

    private ResultActions json(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
            Map<String, ?> body) throws Exception {
        return mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
    }

    private String token(ResultActions result) throws Exception {
        String token = read(result).get("token").asText();
        assertThat(token).hasSizeGreaterThanOrEqualTo(40);
        return token;
    }

    private JsonNode read(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }
}
