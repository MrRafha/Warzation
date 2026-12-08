package com.warzation.realtime;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

/** Com inicialização preguiçosa, os ouvintes de eventos ainda difundem o estado do mundo. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:dev-leve-realtime;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@ActiveProfiles({"test", "dev-leve"})
class DevLeveRealtimeTests {

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper objectMapper;

    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    void worldStateIsBroadcastUnderTheLightProfile() throws Exception {
        // Só o admin abre mundo (Docs/06, E1).
        String worldId = post(null, "/api/v1/admin/worlds",
                Map.of("commandId", uuid(), "scenarioId", "nordeste-teste")).path("world").path("id").asText();
        post("token-de-teste-jogador-1", "/api/v1/worlds/" + worldId + "/join",
                Map.of("commandId", uuid(), "countryId", "PI"));

        try (WsTestClient one = WsTestClient.connect(objectMapper, port, "token-de-teste-jogador-1")) {
            one.send("JOIN_WORLD", "j", Map.of("worldId", worldId));
            assertThat(one.next("WORLD_STATE").path("payload").path("world").path("players").asInt()).isEqualTo(1);

            post("token-de-teste-jogador-2", "/api/v1/worlds/" + worldId + "/join",
                    Map.of("commandId", uuid(), "countryId", "BA"));

            assertThat(one.next("WORLD_STATE").path("payload").path("world").path("players").asInt()).isEqualTo(2);
        }
    }

    private JsonNode post(String token, String path, Map<String, Object> body) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        if (token == null) {
            request.header("X-Admin-Token", "token-de-teste-admin");
        } else {
            request.header("Authorization", "Bearer " + token);
        }
        HttpResponse<String> response = http.send(request
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build(), HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).as(response.body()).isBetween(200, 299);
        return objectMapper.readTree(response.body());
    }

    private static String uuid() {
        return UUID.randomUUID().toString();
    }
}
