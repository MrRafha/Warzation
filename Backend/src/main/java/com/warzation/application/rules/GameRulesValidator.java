package com.warzation.application.rules;

import java.util.ArrayList;
import java.util.List;

/** Verifica as regras de jogo e devolve todos os problemas de uma vez. */
public final class GameRulesValidator {

    public static final int FORMAT_VERSION = 2;

    private GameRulesValidator() {
    }

    public static List<String> validate(GameRulesFile file) {
        List<String> problems = new ArrayList<>();
        if (!Integer.valueOf(FORMAT_VERSION).equals(file.formatVersion())) {
            problems.add("formatVersion precisa ser " + FORMAT_VERSION);
        }
        if (file.provisional() == null) {
            problems.add("provisional é obrigatório (true enquanto os valores forem de teste)");
        }
        validateWorld(file.world(), problems);
        validateClock(file.clock(), problems);
        return problems;
    }

    private static void validateWorld(GameRulesFile.World world, List<String> problems) {
        if (world == null) {
            problems.add("world é obrigatório");
            return;
        }
        atLeast("world.seasonDays", world.seasonDays(), 1, problems);
        atLeast("world.registrationDays", world.registrationDays(), 1, problems);
        if (world.seasonDays() != null && world.registrationDays() != null
                && world.registrationDays() > world.seasonDays()) {
            problems.add("world.registrationDays não pode passar de world.seasonDays");
        }
        atLeast("world.maxPlayers", world.maxPlayers(), 1, problems);
        atLeast("world.startingMoney", world.startingMoney(), 0, problems);
        atLeast("world.maxHp", world.maxHp(), 1, problems);
    }

    private static void validateClock(GameRulesFile.Clock clock, List<String> problems) {
        if (clock == null) {
            problems.add("clock é obrigatório");
            return;
        }
        atLeast("clock.maxCatchUpDays", clock.maxCatchUpDays(), 1, problems);
    }

    private static void atLeast(String field, Integer value, int min, List<String> problems) {
        if (value == null) {
            problems.add(field + " é obrigatório");
        } else if (value < min) {
            problems.add(field + " precisa ser no mínimo " + min);
        }
    }
}
