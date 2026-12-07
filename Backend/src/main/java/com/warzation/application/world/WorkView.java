package com.warzation.application.world;

/**
 * O que um turno de trabalho produziu e como foi dividido. {@code unit} é
 * {@code MONEY} (fábrica de diamante) ou o recurso. {@code ownerLost} é o que
 * não coube no armazém do dono.
 */
public record WorkView(
        String unit,
        long produced,
        long workerShare,
        long ownerShare,
        long ownerLost,
        long wagePaid,
        /** Cota que sobrou na província hoje; nulo na fábrica de diamante. */
        Long quotaLeft,
        int hpSpent,
        int xpGained,
        /** Diamantes ganhos no turno (só na fábrica de diamante). */
        int diamonds) {
}
