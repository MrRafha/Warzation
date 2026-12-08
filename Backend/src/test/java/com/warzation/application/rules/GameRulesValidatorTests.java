package com.warzation.application.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

/** Cada tipo de dado inválido nas regras é apontado pelo validador. */
class GameRulesValidatorTests {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Test
    void theShippedRulesAreValid() throws Exception {
        GameRulesFile file = JSON.readValue(Path.of("data/rules/game-rules.json").toFile(), GameRulesFile.class);
        assertThat(GameRulesValidator.validate(file)).isEmpty();
        assertThat(file.world().seasonEnabled()).isFalse();
        assertThat(file.world().seasonDays()).isEqualTo(45);
        assertThat(file.world().maxPlayers()).isEqualTo(300);
    }

    @Test
    void politicsNeedsItsSectionAndSaneNameLimits() throws Exception {
        assertThat(problemsAfter(rules -> rules.remove("politics"))).contains("politics é obrigatório");
        assertThat(problemsAfter(rules -> section(rules, "politics").put("partyNameMin", 60)))
                .contains("politics.partyNameMin não pode passar de politics.partyNameMax");
        assertThat(problemsAfter(rules -> section(rules, "politics").put("partyAcronymMax", 6)))
                .contains("politics.partyAcronymMax não pode passar de 5 (tamanho da coluna)");
    }

    @Test
    void classesNeedTheirSectionAndATimeCutBelowAll() throws Exception {
        assertThat(problemsAfter(rules -> rules.remove("classes"))).contains("classes é obrigatório");
        assertThat(problemsAfter(rules -> section(rules, "classes").put("academicTimeBp", 10_000)))
                .contains("classes.academicTimeBp precisa ser menor que 10000");
    }

    @Test
    void rejectsTheOldFormat() throws Exception {
        assertThat(problemsAfter(rules -> rules.put("formatVersion", 1))).contains("formatVersion precisa ser 2");
    }

    @Test
    void requiresTheWorldSection() throws Exception {
        assertThat(problemsAfter(rules -> rules.remove("world"))).contains("world é obrigatório");
    }

    @Test
    void rejectsRegistrationLongerThanTheSeason() throws Exception {
        assertThat(problemsAfter(rules -> section(rules, "world").put("registrationDays", 46)))
                .contains("world.registrationDays não pode passar de world.seasonDays");
    }

    @Test
    void requiresTheSeasonSwitch() throws Exception {
        assertThat(problemsAfter(rules -> section(rules, "world").remove("seasonEnabled")))
                .contains("world.seasonEnabled é obrigatório");
    }

    @Test
    @SuppressWarnings("unchecked")
    void requiresEveryFactoryAndAWorkCostThatFitsTheHp() throws Exception {
        assertThat(problemsAfter(rules -> ((Map<String, Object>) section(rules, "economy").get("factories"))
                .remove("OURO"))).contains("economy.factories.OURO é obrigatório");
        assertThat(problemsAfter(rules -> section(rules, "economy").put("workHpCost", 101)))
                .contains("economy.workHpCost não pode passar de world.maxHp");
        assertThat(problemsAfter(rules -> rules.remove("economy"))).contains("economy é obrigatório");
    }

    @Test
    @SuppressWarnings("unchecked")
    void requiresTheSkillsSectionWithEveryPassive() throws Exception {
        assertThat(problemsAfter(rules -> rules.remove("skills"))).contains("skills é obrigatório");
        assertThat(problemsAfter(rules -> ((Map<String, Object>) section(rules, "skills").get("passiveMax"))
                .remove("PROPAGANDA"))).contains("skills.passiveMax.PROPAGANDA é obrigatório");
        assertThat(problemsAfter(rules -> section(rules, "skills").put("vooRapidoBpPerPoint", 400)))
                .contains("skills.vooRapidoBpPerPoint no máximo zeraria o tempo de viagem");
    }

    @Test
    @SuppressWarnings("unchecked")
    void requiresTheBuildingsSectionWithEveryType() throws Exception {
        assertThat(problemsAfter(rules -> rules.remove("buildings"))).contains("buildings é obrigatório");
        assertThat(problemsAfter(rules -> ((Map<String, Object>) section(rules, "buildings").get("types"))
                .remove("HOSPITAL"))).contains("buildings.types.HOSPITAL é obrigatório");
        assertThat(problemsAfter(rules -> section(rules, "buildings").put("healthRegenByIndex", java.util.List.of(3))))
                .contains("buildings.healthRegenByIndex precisa ter 11 valores (índices 0 a 10)");
        assertThat(problemsAfter(rules -> section(rules, "buildings").put("educationMaxBp", 10_000)))
                .contains("buildings.educationMaxBp precisa ser menor que 10000 (100%)");
    }

    @Test
    void rejectsWorldWithoutPlayers() throws Exception {
        assertThat(problemsAfter(rules -> section(rules, "world").put("maxPlayers", 0)))
                .contains("world.maxPlayers precisa ser no mínimo 1");
    }

    @Test
    void rejectsMissingRequiredNumbersInsteadOfTreatingThemAsZero() throws Exception {
        assertThat(problemsAfter(rules -> section(rules, "world").remove("maxHp")))
                .contains("world.maxHp é obrigatório");
    }

    @Test
    void requiresTheClockSection() throws Exception {
        assertThat(problemsAfter(rules -> rules.remove("clock"))).contains("clock é obrigatório");
        assertThat(problemsAfter(rules -> section(rules, "clock").put("maxCatchUpDays", 0)))
                .contains("clock.maxCatchUpDays precisa ser no mínimo 1");
    }

    @Test
    void reportsEveryProblemAtOnce() throws Exception {
        List<String> problems = problemsAfter(rules -> {
            section(rules, "world").put("seasonDays", 0);
            section(rules, "clock").put("maxCatchUpDays", 0);
        });
        assertThat(problems).hasSizeGreaterThanOrEqualTo(2);
    }

    private static List<String> problemsAfter(Consumer<Map<String, Object>> change) throws Exception {
        Map<String, Object> rules = JSON.readValue(Path.of("data/rules/game-rules.json").toFile(),
                new TypeReference<>() { });
        change.accept(rules);
        return GameRulesValidator.validate(JSON.convertValue(rules, GameRulesFile.class));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> section(Map<String, Object> rules, String name) {
        return (Map<String, Object>) rules.get(name);
    }
}
