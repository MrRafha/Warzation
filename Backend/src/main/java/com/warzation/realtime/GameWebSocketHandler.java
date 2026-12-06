package com.warzation.realtime;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.warzation.application.ResourceNotFoundException;
import com.warzation.application.player.Player;
import com.warzation.application.player.PlayerDirectory;
import com.warzation.application.world.WorldRuleException;
import com.warzation.application.world.WorldService;
import com.warzation.application.world.WorldSnapshot;
import java.io.IOException;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

/**
 * Gateway WebSocket em {@code /ws}. Contrato documentado em
 * {@code Docs/03_ARQUITETURA_E_STACK.md}, seção "Contrato do WebSocket".
 */
@Component
public class GameWebSocketHandler extends TextWebSocketHandler {

    static final int MAX_MESSAGE_CHARS = 8 * 1024;
    static final int MAX_FAILED_AUTHENTICATIONS = 3;

    private static final Logger log = LoggerFactory.getLogger(GameWebSocketHandler.class);

    private final ObjectMapper objectMapper;
    private final SessionRegistry registry;
    private final RealtimeSender sender;
    private final PlayerDirectory players;
    private final WorldService worldService;

    public GameWebSocketHandler(
            ObjectMapper objectMapper,
            SessionRegistry registry,
            RealtimeSender sender,
            PlayerDirectory players,
            WorldService worldService) {
        this.objectMapper = objectMapper;
        this.registry = registry;
        this.sender = sender;
        this.players = players;
        this.worldService = worldService;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        WebSocketSession safe = registry.register(session);
        sender.send(safe, ServerMessage.of(ServerMessage.Types.CONNECTED, null, null,
                Map.of("sessionId", session.getId())));
    }

    @Override
    protected void handleTextMessage(WebSocketSession rawSession, TextMessage message) throws IOException {
        WebSocketSession session = registry.get(rawSession.getId()).orElse(rawSession);

        if (message.getPayloadLength() > MAX_MESSAGE_CHARS) {
            log.warn("Sessão {} enviou mensagem acima do limite ({} caracteres)",
                    session.getId(), message.getPayloadLength());
            session.close(CloseStatus.TOO_BIG_TO_PROCESS);
            return;
        }

        JsonNode envelope;
        try {
            envelope = objectMapper.readTree(message.getPayload());
        } catch (JsonProcessingException exception) {
            reject(session, null, "INVALID_MESSAGE", "A mensagem não é um JSON válido", Map.of());
            return;
        }

        if (envelope == null || !envelope.isObject() || !textField(envelope, "type").isPresent()) {
            reject(session, null, "INVALID_MESSAGE", "A mensagem precisa ser um objeto com 'type'", Map.of());
            return;
        }

        String type = textField(envelope, "type").get();
        String messageId = textField(envelope, "id").orElse(null);
        JsonNode payload = envelope.get("payload");

        switch (type) {
            case "AUTHENTICATE" -> authenticate(session, messageId, payload);
            case "PING" -> sender.send(session, ServerMessage.of(ServerMessage.Types.PONG, messageId, null, null));
            case "JOIN_WORLD" -> {
                Optional<Player> player = registry.playerOf(session.getId());
                if (player.isEmpty()) {
                    reject(session, messageId, "UNAUTHENTICATED",
                            "Envie AUTHENTICATE com o token do jogador antes de " + type, Map.of());
                    return;
                }
                joinWorld(session, messageId, player.get(), payload);
            }
            default -> reject(session, messageId, "UNKNOWN_TYPE", "Tipo de mensagem desconhecido: " + type, Map.of());
        }
    }

    private void authenticate(WebSocketSession session, String messageId, JsonNode payload) throws IOException {
        String token = payload == null ? null : textField(payload, "token").orElse(null);
        Optional<Player> player = players.authenticate(token);
        if (player.isEmpty()) {
            int failures = registry.recordFailedAuthentication(session.getId());
            reject(session, messageId, "UNAUTHENTICATED", "Token de jogador inválido", Map.of());
            if (failures >= MAX_FAILED_AUTHENTICATIONS) {
                log.warn("Sessão {} encerrada após {} tentativas de identificação inválidas", session.getId(), failures);
                session.close(CloseStatus.POLICY_VIOLATION);
            }
            return;
        }
        Optional<Player> current = registry.playerOf(session.getId());
        if (current.isPresent() && !current.get().id().equals(player.get().id())) {
            reject(session, messageId, "ALREADY_AUTHENTICATED",
                    "Esta conexão já pertence a " + current.get().id() + "; abra outra conexão para trocar de jogador",
                    Map.of());
            return;
        }
        registry.authenticate(session.getId(), player.get());
        sender.send(session, ServerMessage.of(ServerMessage.Types.AUTHENTICATED, messageId, null, player.get()));
    }

    /** Entra no canal de um mundo; só jogadores ativos. Responde com mundo + mapa. */
    private void joinWorld(WebSocketSession session, String messageId, Player player, JsonNode payload) {
        Optional<String> worldId = payload == null ? Optional.empty() : textField(payload, "worldId");
        if (worldId.isEmpty()) {
            reject(session, messageId, "INVALID_MESSAGE", "JOIN_WORLD exige payload.worldId",
                    Map.of("payload.worldId", "obrigatório"));
            return;
        }
        try {
            WorldSnapshot snapshot = worldService.snapshotFor(player, worldId.get());
            registry.join(session.getId(), WorldStateBroadcaster.channel(worldId.get()));
            sender.send(session, ServerMessage.of(ServerMessage.Types.WORLD_STATE, messageId, worldId.get(), snapshot));
        } catch (ResourceNotFoundException exception) {
            reject(session, messageId, "WORLD_NOT_FOUND", exception.getMessage(), Map.of());
        } catch (WorldRuleException exception) {
            reject(session, messageId, exception.getReason().name(), exception.getMessage(), Map.of());
        }
    }

    private void reject(WebSocketSession session, String messageId, String code, String text,
            Map<String, String> fields) {
        log.warn("Mensagem rejeitada da sessão {}: {} - {}", session.getId(), code, text);
        sender.send(session, ServerMessage.of(ServerMessage.Types.ERROR, messageId, null,
                new ErrorPayload(code, text, fields)));
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.debug("Erro de transporte na sessão {}: {}", session.getId(), exception.getMessage());
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        registry.remove(session.getId());
    }

    private static Optional<String> textField(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || !value.isTextual() || value.asText().isBlank()) {
            return Optional.empty();
        }
        return Optional.of(value.asText());
    }
}
