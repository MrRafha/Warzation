package com.warzation.application.map;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Cenário validado e pronto para consulta. */
public record LoadedScenario(
        ScenarioFile file,
        JsonNode geometry,
        ProvinceGraph graph,
        Set<String> capitals,
        String contentHash) {

    public static LoadedScenario of(ScenarioFile file, JsonNode geometry, String contentHash) {
        ProvinceGraph graph = new ProvinceGraph(
                file.provinces().stream().map(ScenarioFile.Province::id).toList(), file.connections());
        Set<String> capitals = file.states().stream().map(ScenarioFile.State::capital).collect(Collectors.toSet());
        return new LoadedScenario(file, geometry, graph, Set.copyOf(capitals), contentHash);
    }

    public String id() {
        return file.id();
    }

    public Optional<ScenarioFile.Province> province(String provinceId) {
        return file.provinces().stream().filter(p -> p.id().equals(provinceId)).findFirst();
    }

    /** Capital do estado: onde o jogador daquele país começa. */
    public String capitalOf(String stateId) {
        return file.states().stream()
                .filter(state -> state.id().equals(stateId))
                .map(ScenarioFile.State::capital)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Estado desconhecido: " + stateId));
    }

    public Map<String, ScenarioFile.Province> provincesById() {
        return file.provinces().stream()
                .collect(Collectors.toMap(ScenarioFile.Province::id, Function.identity()));
    }
}
