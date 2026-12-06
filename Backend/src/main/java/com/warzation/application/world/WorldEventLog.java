package com.warzation.application.world;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.warzation.domain.world.WorldEvent;
import com.warzation.domain.world.WorldEventRepository;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Grava eventos na transação de quem chamou: se a mudança for desfeita, o
 * evento também é. O mundo deve estar bloqueado (FOR UPDATE) ou recém-criado,
 * o que torna a sequência segura.
 */
@Component
public class WorldEventLog {

    private final WorldEventRepository events;
    private final ObjectMapper objectMapper;

    public WorldEventLog(WorldEventRepository events, ObjectMapper objectMapper) {
        this.events = events;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(String worldId, String type, String accountId, UUID commandId, OffsetDateTime at,
            Map<String, Object> data) {
        String json;
        try {
            json = objectMapper.writeValueAsString(data);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Dados de evento não serializáveis", exception);
        }
        events.save(new WorldEvent(worldId, events.lastSeq(worldId) + 1, type, accountId, commandId, at, json));
    }
}
