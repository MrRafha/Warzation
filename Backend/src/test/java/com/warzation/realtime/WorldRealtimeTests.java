package com.warzation.realtime;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/** Canal do mundo: só jogadores ativos entram e todos recebem as mudanças depois do commit. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class WorldRealtimeTests {

    private static final String TOKEN_1 = "token-de-teste-jogador-1";
    private static final String TOKEN_2 = "token-de-teste-jogador-2";
    private static final String TOKEN_3 = "token-de-teste-jogador-3";

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbc;

    private final HttpClient http = HttpClient.newHttpClient();
    private final List<WsTestClient> clients = new ArrayList<>();
    private String worldId;

    @BeforeEach
    void createWorldWithOnePlayer() throws Exception {
        jdbc.update("UPDATE accounts SET active_world_id = NULL");
        worldId = adminPost("/api/v1/admin/worlds", Map.of("commandId", uuid(), "scenarioId", "nordeste-teste"))
                .path("world").path("id").asText();
        post(TOKEN_1, "/api/v1/worlds/" + worldId + "/join", Map.of("commandId", uuid(), "countryId", "PI"));
    }

    @AfterEach
    void close() throws Exception {
        for (WsTestClient client : clients) {
            client.close();
        }
    }

    @Test
    void playersInTheChannelSeeOthersJoining() throws Exception {
        WsTestClient one = connect(TOKEN_1);
        one.send("JOIN_WORLD", "w1", Map.of("worldId", worldId));
        JsonNode first = one.next("WORLD_STATE");
        assertThat(first.path("replyTo").asText()).isEqualTo("w1");
        assertThat(first.path("payload").path("world").path("players").asInt()).isEqualTo(1);
        assertThat(first.path("payload").path("map").path("provinces")).hasSize(24);

        post(TOKEN_2, "/api/v1/worlds/" + worldId + "/join", Map.of("commandId", uuid(), "countryId", "BA"));

        JsonNode after = one.next("WORLD_STATE");
        assertThat(after.path("payload").path("world").path("players").asInt()).isEqualTo(2);
    }

    @Test
    void onlyActivePlayersEnterTheChannel() throws Exception {
        WsTestClient outsider = connect(TOKEN_3);
        outsider.send("JOIN_WORLD", "w3", Map.of("worldId", worldId));
        assertThat(outsider.next("ERROR").path("payload").path("code").asText()).isEqualTo("NOT_IN_WORLD");

        post(TOKEN_2, "/api/v1/worlds/" + worldId + "/join", Map.of("commandId", uuid(), "countryId", "BA"));
        assertThat(outsider.receives("WORLD_STATE", Duration.ofMillis(500))).isFalse();

        outsider.send("JOIN_WORLD", "w4", Map.of("worldId", "mundo-inexistente"));
        assertThat(outsider.next("ERROR").path("payload").path("code").asText()).isEqualTo("WORLD_NOT_FOUND");
        outsider.send("JOIN_WORLD", "w5", Map.of());
        assertThat(outsider.next("ERROR").path("payload").path("code").asText()).isEqualTo("INVALID_MESSAGE");
    }

    private WsTestClient connect(String token) throws Exception {
        WsTestClient client = WsTestClient.connect(objectMapper, port, token);
        clients.add(client);
        return client;
    }

    /** Abrir mundo é só do admin (Docs/06, E1). */
    private JsonNode adminPost(String path, Map<String, Object> body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("X-Admin-Token", "token-de-teste-admin")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).as("POST %s: %s", path, response.body()).isBetween(200, 299);
        return objectMapper.readTree(response.body());
    }

    private JsonNode post(String token, String path, Map<String, Object> body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).as("POST %s: %s", path, response.body()).isBetween(200, 299);
        return objectMapper.readTree(response.body());
    }

    private static String uuid() {
        return UUID.randomUUID().toString();
    }
}
