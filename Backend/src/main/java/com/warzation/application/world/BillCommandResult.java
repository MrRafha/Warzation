package com.warzation.application.world;

import java.util.UUID;

/** Resultado de um comando de projeto de lei: os projetos do país depois dele. */
public record BillCommandResult(UUID commandId, WorldCommandResult.Status status, String billId, BillsView bills) {
}
