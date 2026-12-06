package com.warzation.application.world;

import java.util.UUID;

/** {@code APPLIED} na primeira execução; {@code DUPLICATE} quando o mesmo commandId é reenviado. */
public record WorldCommandResult(UUID commandId, Status status, WorldView world) {

    public enum Status {
        APPLIED,
        DUPLICATE
    }
}
