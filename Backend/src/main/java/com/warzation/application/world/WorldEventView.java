package com.warzation.application.world;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.OffsetDateTime;
import java.util.UUID;

public record WorldEventView(
        long seq,
        String type,
        String accountId,
        String accountName,
        UUID commandId,
        OffsetDateTime occurredAt,
        JsonNode data) {
}
