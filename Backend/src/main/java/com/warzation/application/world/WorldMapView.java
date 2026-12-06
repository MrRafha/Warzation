package com.warzation.application.world;

import java.util.List;

/**
 * Dono de cada província do mundo, na ordem do cenário. A geometria vem de
 * {@code GET /api/v1/scenarios/{scenarioId}}, que tem ETag.
 */
public record WorldMapView(String worldId, String scenarioId, List<Country> countries, List<Province> provinces) {

    public record Country(String id, String name) {
    }

    public record Province(String id, String countryId) {
    }
}
