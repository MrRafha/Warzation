package com.warzation.realtime;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.warzation.domain.world.World;
import com.warzation.domain.world.WorldRepository;
import com.warzation.domain.world.WorldStatus;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WorldControllerTests {

    static final String PLAYER_1 = "Bearer token-de-teste-jogador-1";
    static final String PLAYER_2 = "Bearer token-de-teste-jogador-2";
    static final String PLAYER_3 = "Bearer token-de-teste-jogador-3";

    private static final String ADMIN_TOKEN = "token-de-teste-admin";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private WorldRepository worldRepository;

    @Autowired
    private JdbcTemplate jdbc;

    private String worldId;

    @BeforeEach
    void createWorld() throws Exception {
        // O banco H2 é compartilhado entre os testes: ninguém começa dentro de um mundo.
        jdbc.update("UPDATE accounts SET active_world_id = NULL");
        JsonNode created = json(create(PLAYER_1, uuid(), "nordeste-teste", "Mundo de teste")
                .andExpect(status().isCreated()));
        worldId = created.path("world").path("id").asText();
    }

    @Test
    void createdWorldIsOpenWithNineCountries() throws Exception {
        mockMvc.perform(get("/api/v1/worlds/{id}", worldId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", equalTo("Mundo de teste")))
                .andExpect(jsonPath("$.status", equalTo("OPEN")))
                .andExpect(jsonPath("$.acceptingPlayers", equalTo(true)))
                .andExpect(jsonPath("$.players", equalTo(0)))
                .andExpect(jsonPath("$.maxPlayers", equalTo(300)))
                .andExpect(jsonPath("$.day", equalTo(0)))
                // Fase A: mundo único sem temporada, como no Diplomacia.
                .andExpect(jsonPath("$.seasonDays").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.registrationEndsAt").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.endsAt").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.countries", hasSize(9)))
                .andExpect(jsonPath("$.countries[0].id", equalTo("MA")))
                .andExpect(jsonPath("$.countries[0].name", equalTo("Maranhão")))
                .andExpect(jsonPath("$.countries[0].provinces", equalTo(3)))
                .andExpect(jsonPath("$.countries[3].id", equalTo("RN")))
                .andExpect(jsonPath("$.countries[3].provinces", equalTo(2)));

        mockMvc.perform(get("/api/v1/worlds"))
                .andExpect(jsonPath("$[*].id", hasItem(worldId)));
        mockMvc.perform(get("/api/v1/worlds").param("status", "OPEN"))
                .andExpect(jsonPath("$[*].id", hasItem(worldId)));
        mockMvc.perform(get("/api/v1/worlds").param("status", "FINISHED"))
                .andExpect(jsonPath("$[*].id", not(hasItem(worldId))));
    }

    @Test
    void createsWithDefaultNameAndRejectsUnknownScenario() throws Exception {
        create(PLAYER_2, uuid(), "nordeste-teste", null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.world.name", org.hamcrest.Matchers.startsWith("Mundo ")));
        create(PLAYER_2, uuid(), "nao-existe", null).andExpect(status().isNotFound());
        create(PLAYER_2, uuid(), "nordeste-teste", "x".repeat(61)).andExpect(status().isBadRequest());
        create(null, uuid(), "nordeste-teste", null).andExpect(status().isUnauthorized());
    }

    @Test
    void onlyTheAdminOpensWorlds() throws Exception {
        mockMvc.perform(post("/api/v1/admin/worlds").header("X-Admin-Token", "errado")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("commandId", uuid(), "scenarioId", "nordeste-teste"))))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/worlds").header("Authorization", PLAYER_1)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("commandId", uuid(), "scenarioId", "nordeste-teste"))))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void adminListsPlayersAndFinishesTheWorld() throws Exception {
        mockMvc.perform(get("/api/v1/admin/worlds").header("X-Admin-Token", "errado"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/admin/worlds").header("X-Admin-Token", ADMIN_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(worldId)));

        joinAuto(PLAYER_1, uuid()).andExpect(status().isCreated());
        joinAuto(PLAYER_2, uuid()).andExpect(status().isCreated());
        leave(PLAYER_2, uuid()).andExpect(status().isCreated());
        mockMvc.perform(get("/api/v1/admin/worlds/{id}/players", worldId).header("X-Admin-Token", ADMIN_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                // Ativos primeiro; quem saiu vem depois, com leftAt.
                .andExpect(jsonPath("$[0].leftAt").value(nullValue()))
                .andExpect(jsonPath("$[0].countryId", equalTo("MA")))
                .andExpect(jsonPath("$[0].level", equalTo(1)))
                .andExpect(jsonPath("$[1].leftAt").value(not(nullValue())));
        mockMvc.perform(get("/api/v1/admin/worlds/{id}/players", "nao-existe").header("X-Admin-Token", ADMIN_TOKEN))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/admin/worlds/{id}/finish", worldId).header("X-Admin-Token", "errado"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/admin/worlds/{id}/finish", worldId).header("X-Admin-Token", ADMIN_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", equalTo("FINISHED")))
                .andExpect(jsonPath("$.acceptingPlayers", equalTo(false)))
                .andExpect(jsonPath("$.players", equalTo(0)));
        // O jogador saiu junto e não entra mais; encerrar de novo não muda nada.
        mockMvc.perform(get("/api/v1/accounts/me").header("Authorization", PLAYER_1))
                .andExpect(jsonPath("$.activeWorldId").value(nullValue()));
        joinAuto(PLAYER_1, uuid()).andExpect(status().is4xxClientError());
        mockMvc.perform(post("/api/v1/admin/worlds/{id}/finish", worldId).header("X-Admin-Token", ADMIN_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", equalTo("FINISHED")));
        mockMvc.perform(get("/api/v1/worlds/{id}/events", worldId))
                .andExpect(jsonPath("$[*].type", hasItem("WORLD_FINISHED")));
    }

    @Test
    void withoutCountryThePlayerStartsInTheEmptiestProvince() throws Exception {
        // Ninguém no mundo: a primeira província do cenário; depois, a seguinte (a primeira já tem um).
        String first = uuid();
        joinAuto(PLAYER_1, first).andExpect(status().isCreated());
        mockMvc.perform(get("/api/v1/worlds/{id}/me", worldId).header("Authorization", PLAYER_1))
                .andExpect(jsonPath("$.location.id", equalTo("ma-sao-luis")))
                .andExpect(jsonPath("$.citizenship.id", equalTo("MA")));
        joinAuto(PLAYER_1, first).andExpect(status().isOk())
                .andExpect(jsonPath("$.status", equalTo("DUPLICATE")));
        joinAuto(PLAYER_2, uuid()).andExpect(status().isCreated());
        mockMvc.perform(get("/api/v1/worlds/{id}/me", worldId).header("Authorization", PLAYER_2))
                .andExpect(jsonPath("$.location.id", equalTo("ma-imperatriz")));
    }

    @Test
    void enteringTheGamePicksTheOpenWorldAndKeepsTheCharacter() throws Exception {
        jdbc.update("UPDATE worlds SET status = 'FINISHED' WHERE id <> ?", worldId);
        String command = uuid();
        enter(PLAYER_1, command).andExpect(status().isCreated())
                .andExpect(jsonPath("$.world.id", equalTo(worldId)));
        enter(PLAYER_1, command).andExpect(status().isOk())
                .andExpect(jsonPath("$.status", equalTo("DUPLICATE")));
        enter(PLAYER_1, uuid()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("ALREADY_JOINED")));
        leave(PLAYER_1, uuid()).andExpect(status().isCreated());
        // Um mundo mais novo não tira o jogador do mundo onde já tem personagem.
        create(PLAYER_1, uuid(), "nordeste-teste", "Mais novo").andExpect(status().isCreated());
        enter(PLAYER_1, uuid()).andExpect(jsonPath("$.world.id", equalTo(worldId)));
        leave(PLAYER_1, uuid()).andExpect(status().isCreated());
        jdbc.update("UPDATE worlds SET status = 'FINISHED'");
        enter(PLAYER_1, uuid()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("NO_OPEN_WORLD")));
    }

    @Test
    void twoAccountsJoinDifferentCountriesAndSeeTheMap() throws Exception {
        join(PLAYER_1, uuid(), "PI").andExpect(status().isCreated())
                .andExpect(jsonPath("$.status", equalTo("APPLIED")))
                .andExpect(jsonPath("$.world.players", equalTo(1)));
        join(PLAYER_2, uuid(), "BA").andExpect(status().isCreated())
                .andExpect(jsonPath("$.world.players", equalTo(2)))
                .andExpect(jsonPath("$.world.countries[1].players", equalTo(1)))
                .andExpect(jsonPath("$.world.countries[8].players", equalTo(1)));

        mockMvc.perform(get("/api/v1/worlds/{id}/me", worldId).header("Authorization", PLAYER_1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountId", equalTo("jogador-1")))
                .andExpect(jsonPath("$.level", equalTo(1)))
                .andExpect(jsonPath("$.xp", equalTo(0)))
                .andExpect(jsonPath("$.hp", equalTo(100)))
                .andExpect(jsonPath("$.maxHp", equalTo(100)))
                .andExpect(jsonPath("$.money", equalTo(5000)))
                .andExpect(jsonPath("$.citizenship.id", equalTo("PI")))
                .andExpect(jsonPath("$.citizenship.name", equalTo("Piauí")))
                .andExpect(jsonPath("$.location.id", equalTo("pi-teresina")))
                .andExpect(jsonPath("$.location.name", equalTo("Teresina")));

        mockMvc.perform(get("/api/v1/accounts/me").header("Authorization", PLAYER_2))
                .andExpect(jsonPath("$.activeWorldId", equalTo(worldId)));

        mockMvc.perform(get("/api/v1/worlds/{id}/map", worldId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scenarioId", equalTo("nordeste-teste")))
                .andExpect(jsonPath("$.countries", hasSize(9)))
                .andExpect(jsonPath("$.provinces", hasSize(24)))
                .andExpect(jsonPath("$.provinces[?(@.id == 'ba-salvador')].countryId", hasItem("BA")))
                .andExpect(jsonPath("$.provinces[?(@.id == 'pi-teresina')].countryId", hasItem("PI")));

        mockMvc.perform(get("/api/v1/worlds/{id}/provinces/{p}", worldId, "pi-teresina"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", equalTo("Teresina")))
                .andExpect(jsonPath("$.countryId", equalTo("PI")))
                .andExpect(jsonPath("$.countryName", equalTo("Piauí")))
                .andExpect(jsonPath("$.coastal", equalTo(false)))
                .andExpect(jsonPath("$.playersHere", equalTo(1)));
        mockMvc.perform(get("/api/v1/worlds/{id}/provinces/{p}", worldId, "nao-existe"))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/worlds/{id}/events", worldId))
                .andExpect(jsonPath("$[*].type", org.hamcrest.Matchers.contains(
                        "WORLD_CREATED", "PLAYER_JOINED", "PLAYER_JOINED")))
                .andExpect(jsonPath("$[1].accountName", equalTo("Jogador 1")))
                .andExpect(jsonPath("$[1].data.countryId", equalTo("PI")));
    }

    @Test
    void resendingJoinIsDuplicateAndReusingCommandIdIsConflict() throws Exception {
        String command = uuid();
        join(PLAYER_1, command, "PI").andExpect(status().isCreated());
        join(PLAYER_1, command, "PI").andExpect(status().isOk())
                .andExpect(jsonPath("$.status", equalTo("DUPLICATE")))
                .andExpect(jsonPath("$.world.players", equalTo(1)));
        join(PLAYER_1, command, "CE").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("COMMAND_CONFLICT")));
        join(PLAYER_2, command, "PI").andExpect(status().isConflict());
        join(PLAYER_1, uuid(), "CE").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("ALREADY_JOINED")));
    }

    @Test
    void anAccountHasOneActiveWorld() throws Exception {
        join(PLAYER_1, uuid(), "PI").andExpect(status().isCreated());
        String other = json(create(PLAYER_1, uuid(), "nordeste-teste", "Outro")).path("world").path("id").asText();

        joinWorld(other, PLAYER_1, uuid(), "CE").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("ACTIVE_IN_OTHER_WORLD")));

        leave(PLAYER_1, uuid()).andExpect(status().isCreated());
        mockMvc.perform(get("/api/v1/accounts/me").header("Authorization", PLAYER_1))
                .andExpect(jsonPath("$.activeWorldId", nullValue()));
        mockMvc.perform(get("/api/v1/worlds/{id}/me", worldId).header("Authorization", PLAYER_1))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code", equalTo("NOT_IN_WORLD")));
        joinWorld(other, PLAYER_1, uuid(), "CE").andExpect(status().isCreated());
    }

    @Test
    void returningPlayerKeepsCitizenship() throws Exception {
        join(PLAYER_1, uuid(), "PI").andExpect(status().isCreated());
        leave(PLAYER_1, uuid()).andExpect(status().isCreated());
        leave(PLAYER_1, uuid()).andExpect(status().isForbidden());

        join(PLAYER_1, uuid(), "CE").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("CITIZENSHIP_LOCKED")));
        join(PLAYER_1, uuid(), "PI").andExpect(status().isCreated())
                .andExpect(jsonPath("$.world.players", equalTo(1)));
        mockMvc.perform(get("/api/v1/worlds/{id}/events", worldId))
                .andExpect(jsonPath("$[3].type", equalTo("PLAYER_JOINED")))
                .andExpect(jsonPath("$[3].data.returning", equalTo(true)));
    }

    @Test
    void rejectsUnknownCountryFullWorldAndClosedRegistration() throws Exception {
        join(PLAYER_1, uuid(), "XX").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.countryId").exists());

        changeWorld(world -> world.changeMaxPlayers(1));
        join(PLAYER_1, uuid(), "PI").andExpect(status().isCreated());
        join(PLAYER_2, uuid(), "PI").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("WORLD_FULL")));

        changeWorld(world -> world.changeStatus(WorldStatus.FINISHED));
        join(PLAYER_3, uuid(), "PI").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("WORLD_NOT_OPEN")));

        mockMvc.perform(post("/api/v1/worlds/{id}/join", "nao-existe")
                        .header("Authorization", PLAYER_3)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("commandId", uuid(), "countryId", "PI"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void registrationClosesAfterTheConfiguredDays() throws Exception {
        jdbc.update("UPDATE worlds SET registration_ends_at = ? WHERE id = ?",
                java.sql.Timestamp.from(java.time.Instant.now().minusSeconds(1)), worldId);
        join(PLAYER_1, uuid(), "PI").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code", equalTo("REGISTRATION_CLOSED")));
        mockMvc.perform(get("/api/v1/worlds/{id}", worldId))
                .andExpect(jsonPath("$.acceptingPlayers", equalTo(false)));
    }

    private void changeWorld(Consumer<World> change) {
        World world = worldRepository.findById(worldId).orElseThrow();
        change.accept(world);
        worldRepository.save(world);
    }

    private ResultActions create(String auth, String commandId, String scenarioId, String name) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("commandId", commandId);
        body.put("scenarioId", scenarioId);
        if (name != null) {
            body.put("name", name);
        }
        // Abrir mundo é só do admin (Docs/06, E1): auth nulo manda sem token.
        var request = post("/api/v1/admin/worlds")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body));
        if (auth != null) {
            request.header("X-Admin-Token", ADMIN_TOKEN);
        }
        return mockMvc.perform(request);
    }

    private ResultActions joinAuto(String auth, String commandId) throws Exception {
        return mockMvc.perform(post("/api/v1/worlds/{id}/join", worldId)
                .header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("commandId", commandId))));
    }

    private ResultActions enter(String auth, String commandId) throws Exception {
        return mockMvc.perform(post("/api/v1/enter")
                .header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("commandId", commandId))));
    }

    private ResultActions join(String auth, String commandId, String countryId) throws Exception {
        return joinWorld(worldId, auth, commandId, countryId);
    }

    private ResultActions joinWorld(String id, String auth, String commandId, String countryId) throws Exception {
        return mockMvc.perform(post("/api/v1/worlds/{id}/join", id)
                .header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("commandId", commandId, "countryId", countryId))));
    }

    private ResultActions leave(String auth, String commandId) throws Exception {
        return mockMvc.perform(post("/api/v1/worlds/{id}/leave", worldId)
                .header("Authorization", auth)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("commandId", commandId))));
    }

    private JsonNode json(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private static String uuid() {
        return UUID.randomUUID().toString();
    }
}
