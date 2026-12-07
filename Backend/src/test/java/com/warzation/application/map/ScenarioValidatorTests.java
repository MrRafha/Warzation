package com.warzation.application.map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

class ScenarioValidatorTests {

    @Test
    void acceptsTheMinimalScenario() {
        assertThatCode(() -> validate(s -> { }, 8)).doesNotThrowAnyException();
    }

    @Test
    void rejectsDuplicatedProvinceIds() {
        assertThat(problems(s -> TestScenarios.provinces(s).get(1).put("id", "p1"), 8))
                .anyMatch(p -> p.contains("província duplicado: p1"));
    }

    @Test
    void rejectsConnectionsToUnknownProvincesSelfLoopsAndDuplicates() {
        List<String> problems = problems(s -> {
            TestScenarios.connections(s).add(new ArrayList<>(List.of("p1", "p99")));
            TestScenarios.connections(s).add(new ArrayList<>(List.of("p2", "p2")));
            TestScenarios.connections(s).add(new ArrayList<>(List.of("p2", "p1")));
        }, 8);

        assertThat(problems)
                .anyMatch(p -> p.contains("inexistente p99"))
                .anyMatch(p -> p.contains("com ela mesma"))
                .anyMatch(p -> p.contains("duplicada p2 - p1"));
    }

    @Test
    void rejectsDisconnectedGraph() {
        assertThat(problems(s -> TestScenarios.connections(s).remove(3), 8))
                .anyMatch(p -> p.contains("não é conexo"));
    }

    @Test
    void enforcesProvinceCountAndProvincesPerState() {
        assertThat(problems(s -> {
            TestScenarios.provinces(s).remove(7);
            TestScenarios.connections(s).remove(6);
        }, 7))
                .anyMatch(p -> p.contains("8 a 30 províncias; há 7"))
                .anyMatch(p -> p.contains("estado DD: precisa de 2 a 3 províncias; há 1"));
    }

    @Test
    void rejectsUnknownStateAndTerrain() {
        assertThat(problems(s -> {
            TestScenarios.provinces(s).get(0).put("state", "ZZ");
            TestScenarios.provinces(s).get(0).put("terrain", "VULCAO");
        }, 8))
                .anyMatch(p -> p.contains("estado desconhecido ZZ"))
                .anyMatch(p -> p.contains("terreno desconhecido VULCAO"));
    }

    @Test
    void factoryBonusNeedsEveryTypeBetweenThreeAndTwentyPercent() {
        assertThat(problems(s -> TestScenarios.provinces(s).get(0).put("factoryBonus",
                new java.util.HashMap<>(java.util.Map.of("DIAMANTE", 21, "COURO", 3, "TRM", 3, "PETROLEO", 3))), 8))
                .anyMatch(p -> p.contains("factoryBonus sem OURO"))
                .anyMatch(p -> p.contains("factoryBonus de DIAMANTE precisa ficar entre 3 e 20"));
    }

    @Test
    void everyStateNeedsACapitalInsideIt() {
        List<String> problems = problems(s -> {
            TestScenarios.states(s).get(0).remove("capital");
            TestScenarios.states(s).get(1).put("capital", "p5");
            TestScenarios.states(s).get(2).put("capital", "p99");
        }, 8);

        assertThat(problems)
                .anyMatch(p -> p.contains("estado AA: capital ausente"))
                .anyMatch(p -> p.contains("estado BB: a capital p5 é de outro estado"))
                .anyMatch(p -> p.contains("estado CC: capital é província inexistente p99"));
    }

    @Test
    void requiresOneGeometryPerProvince() {
        assertThat(problems(s -> { }, 7)).anyMatch(p -> p.contains("províncias sem geometria: [p8]"));
        assertThat(problems(s -> { }, 9)).anyMatch(p -> p.contains("geometrias sem província: [p9]"));
    }

    @Test
    void reportsEveryProblemAtOnce() {
        assertThat(problems(s -> {
            TestScenarios.provinces(s).get(0).put("terrain", "X");
            TestScenarios.provinces(s).get(1).put("terrain", "Y");
        }, 8)).hasSizeGreaterThanOrEqualTo(2);
    }

    private static void validate(Consumer<Map<String, Object>> change, int geometries) {
        Map<String, Object> scenario = TestScenarios.valid();
        change.accept(scenario);
        ScenarioFile file = TestScenarios.MAPPER.convertValue(scenario, ScenarioFile.class);
        JsonNode geometry = TestScenarios.MAPPER.valueToTree(TestScenarios.geometryFor(geometries));
        ScenarioValidator.validate(file, geometry, "teste/scenario.json");
    }

    private static List<String> problems(Consumer<Map<String, Object>> change, int geometries) {
        ScenarioValidationException exception = catchThrowableOfType(ScenarioValidationException.class,
                () -> validate(change, geometries));
        assertThat(exception).as("o cenário deveria ser rejeitado").isNotNull();
        assertThat(exception.getSource()).isEqualTo("teste/scenario.json");
        return exception.getProblems();
    }
}
