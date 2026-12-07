package com.warzation.application.world;

import java.util.List;

/**
 * Custo e tempo de uma viagem, sem viajar. {@code route} inclui a origem e o
 * destino; {@code hops} é o número de fronteiras cruzadas.
 */
public record TravelQuote(
        PlayerView.Place from,
        PlayerView.Place to,
        List<PlayerView.Place> route,
        int hops,
        long cost,
        long seconds,
        boolean affordable,
        /** Países de fronteiras fechadas na rota em que falta visto; vazio se a viagem pode seguir. */
        List<PlayerView.Place> visasNeeded) {
}
