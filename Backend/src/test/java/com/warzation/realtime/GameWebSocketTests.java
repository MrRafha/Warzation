package com.warzation.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.warzation.application.player.Player;
import com.warzation.application.world.WorldService;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

/**
 * Segurança e contrato do gateway WebSocket: identificação obrigatória,
 * mensagens inválidas rejeitadas, origem conferida no handshake. O canal do
 * mundo em si é testado em {@link WorldRealtimeTests}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:game-websocket;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
@ActiveProfiles("test")
class GameWebSocketTests {

    private static final String ALLOWED_ORIGIN = "http://localhost:5173";
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private WorldService worldService;

    private final List<TestClient> clients = new ArrayList<>();

    @AfterEach
    void closeClients() throws Exception {
        for (TestClient client : clients) {
            client.close();
        }
    }

    @Test
    void invalidMessagesAreRejected() throws Exception {
        TestClient alice = connect();

        alice.sendRaw("{ isto não é json");
        assertThat(alice.next("ERROR").path("payload").path("code").asText()).isEqualTo("INVALID_MESSAGE");

        alice.send("FAZER_QUALQUER_COISA", "x", Map.of());
        assertThat(alice.next("ERROR").path("payload").path("code").asText()).isEqualTo("UNKNOWN_TYPE");

        alice.send("JOIN_WORLD", "sem-id", Map.of());
        JsonNode error = alice.next("ERROR");
        assertThat(error.path("replyTo").asText()).isEqualTo("sem-id");
        assertThat(error.path("payload").path("code").asText()).isEqualTo("INVALID_MESSAGE");

        alice.send("JOIN_WORLD", "inexistente", Map.of("worldId", "mundo-que-nao-existe"));
        assertThat(alice.next("ERROR").path("payload").path("code").asText()).isEqualTo("WORLD_NOT_FOUND");
    }

    @Test
    void theOldRoomAndMatchMessagesNoLongerExist() throws Exception {
        TestClient alice = connect();
        for (String type : List.of("JOIN_ROOM", "LEAVE_ROOM", "COMMAND", "JOIN_MATCH")) {
            alice.send(type, type, Map.of());
            JsonNode error = alice.next("ERROR");
            assertThat(error.path("replyTo").asText()).isEqualTo(type);
            assertThat(error.path("payload").path("code").asText()).isEqualTo("UNKNOWN_TYPE");
        }
    }

    @Test
    void unauthenticatedSessionCannotJoinAWorld() throws Exception {
        String worldId = worldService.create(new Player("jogador-1", "Jogador 1"), UUID.randomUUID(),
                "nordeste-teste", null).world().id();
        TestClient anonymous = connect(ALLOWED_ORIGIN);

        anonymous.send("JOIN_WORLD", "join", Map.of("worldId", worldId));
        assertThat(anonymous.next("ERROR").path("payload").path("code").asText()).isEqualTo("UNAUTHENTICATED");

        anonymous.send("AUTHENTICATE", "auth", Map.of("token", "token-que-nao-existe-123"));
        assertThat(anonymous.next("ERROR").path("payload").path("code").asText()).isEqualTo("UNAUTHENTICATED");
    }

    @Test
    void connectionCannotSwitchToAnotherPlayer() throws Exception {
        TestClient alice = connectAs(TOKEN_1);

        alice.send("AUTHENTICATE", "switch", Map.of("token", TOKEN_2));

        assertThat(alice.next("ERROR").path("payload").path("code").asText()).isEqualTo("ALREADY_AUTHENTICATED");
    }

    @Test
    void repeatedInvalidTokensCloseTheConnection() throws Exception {
        TestClient intruder = connect(ALLOWED_ORIGIN);

        for (int attempt = 1; attempt <= 3; attempt++) {
            intruder.send("AUTHENTICATE", "a" + attempt, Map.of("token", "token-errado-" + attempt + "-xxxxxxxx"));
            intruder.next("ERROR");
        }

        long deadline = System.nanoTime() + TIMEOUT.toNanos();
        while (intruder.session.isOpen() && System.nanoTime() < deadline) {
            Thread.sleep(20);
        }
        assertThat(intruder.session.isOpen()).isFalse();
    }

    @Test
    void pingIsAnswered() throws Exception {
        TestClient alice = connect();
        alice.send("PING", "p1", null);
        assertThat(alice.next("PONG").path("replyTo").asText()).isEqualTo("p1");
    }

    @Test
    void handshakeFromUnknownOriginIsRefused() {
        assertThatThrownBy(() -> connect("http://site-malicioso.example"))
                .isInstanceOf(ExecutionException.class);
    }

    private static final String TOKEN_1 = "token-de-teste-jogador-1";
    private static final String TOKEN_2 = "token-de-teste-jogador-2";

    /** Conecta e se identifica como jogador 1. */
    private TestClient connect() throws Exception {
        return connectAs(TOKEN_1);
    }

    private TestClient connectAs(String token) throws Exception {
        TestClient client = connect(ALLOWED_ORIGIN);
        client.send("AUTHENTICATE", "auth", Map.of("token", token));
        assertThat(client.next("AUTHENTICATED").path("replyTo").asText()).isEqualTo("auth");
        return client;
    }

    private TestClient connect(String origin) throws Exception {
        TestClient client = new TestClient(objectMapper);
        WebSocketHttpHeaders headers = new WebSocketHttpHeaders();
        headers.setOrigin(origin);
        client.session = new StandardWebSocketClient()
                .execute(client, headers, URI.create("ws://localhost:" + port + RealtimeConfiguration.ENDPOINT))
                .get(TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        clients.add(client);
        assertThat(client.next("CONNECTED").path("payload").path("sessionId").asText()).isNotBlank();
        return client;
    }

    private static final class TestClient extends TextWebSocketHandler {

        private final ObjectMapper objectMapper;
        private final List<JsonNode> received = new ArrayList<>();
        private WebSocketSession session;

        private TestClient(ObjectMapper objectMapper) {
            this.objectMapper = objectMapper;
        }

        @Override
        protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
            JsonNode parsed = objectMapper.readTree(message.getPayload());
            synchronized (received) {
                received.add(parsed);
                received.notifyAll();
            }
        }

        void send(String type, String id, Object payload) throws Exception {
            Map<String, Object> envelope = new LinkedHashMap<>();
            envelope.put("type", type);
            envelope.put("id", id);
            if (payload != null) {
                envelope.put("payload", payload);
            }
            sendRaw(objectMapper.writeValueAsString(envelope));
        }

        void sendRaw(String text) throws Exception {
            session.sendMessage(new TextMessage(text));
        }

        /**
         * Remove e devolve a primeira mensagem do tipo pedido, esperando até o
         * timeout. Mensagens de outros tipos continuam na fila, na ordem.
         */
        JsonNode next(String type) throws InterruptedException {
            long deadline = System.nanoTime() + TIMEOUT.toNanos();
            synchronized (received) {
                while (true) {
                    for (Iterator<JsonNode> it = received.iterator(); it.hasNext(); ) {
                        JsonNode message = it.next();
                        if (type.equals(message.path("type").asText())) {
                            it.remove();
                            return message;
                        }
                    }
                    long remainingMs = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime());
                    if (remainingMs <= 0) {
                        throw new AssertionError("Nenhuma mensagem " + type + " recebida em " + TIMEOUT
                                + "; recebidas: " + received);
                    }
                    received.wait(remainingMs);
                }
            }
        }

        void close() throws Exception {
            if (session != null && session.isOpen()) {
                session.close();
            }
        }
    }
}
