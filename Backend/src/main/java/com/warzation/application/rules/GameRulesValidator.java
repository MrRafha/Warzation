package com.warzation.application.rules;

import com.warzation.domain.economy.FactoryType;
import com.warzation.domain.skill.Passive;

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
        validatePlayer(file.player(), file.world(), problems);
        validateTravel(file.travel(), problems);
        validateSkills(file.skills(), problems);
        validateEconomy(file.economy(), file.world(), problems);
        return problems;
    }

    private static void validateWorld(GameRulesFile.World world, List<String> problems) {
        if (world == null) {
            problems.add("world é obrigatório");
            return;
        }
        if (world.seasonEnabled() == null) {
            problems.add("world.seasonEnabled é obrigatório");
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

    private static void validatePlayer(GameRulesFile.Player player, GameRulesFile.World world,
            List<String> problems) {
        if (player == null) {
            problems.add("player é obrigatório");
            return;
        }
        atLeast("player.xpPerLevel", player.xpPerLevel(), 1, problems);
        atLeast("player.hpRegenPerTick", player.hpRegenPerTick(), 1, problems);
        atLeast("player.hpTickMinutes", player.hpTickMinutes(), 1, problems);
        atLeast("player.pillCooldownMinutes", player.pillCooldownMinutes(), 0, problems);
        if (world != null && world.maxHp() != null && player.hpRegenPerTick() != null
                && player.hpRegenPerTick() > world.maxHp()) {
            problems.add("player.hpRegenPerTick não pode passar de world.maxHp");
        }
    }

    private static void validateTravel(GameRulesFile.Travel travel, List<String> problems) {
        if (travel == null) {
            problems.add("travel é obrigatório");
            return;
        }
        atLeast("travel.costPerHop", travel.costPerHop(), 0, problems);
        atLeast("travel.minutesPerHop", travel.minutesPerHop(), 1, problems);
    }

    private static void validateSkills(GameRulesFile.Skills skills, List<String> problems) {
        if (skills == null) {
            problems.add("skills é obrigatório");
            return;
        }
        atLeast("skills.maxLevel", skills.maxLevel(), 2, problems);
        atLeast("skills.costPerLevel", skills.costPerLevel(), 0, problems);
        atLeast("skills.timeBaseSeconds", skills.timeBaseSeconds(), 1, problems);
        atLeast("skills.timeExponentPermille", skills.timeExponentPermille(), 0, problems);
        atLeast("skills.academicReductionPerIndexBp", skills.academicReductionPerIndexBp(), 0, problems);
        atLeast("skills.quartelPowerBp", skills.quartelPowerBp(), 0, problems);
        atLeast("skills.quartelCapacityPerLevel", skills.quartelCapacityPerLevel(), 0, problems);
        atLeast("skills.tecnicasDamageBp", skills.tecnicasDamageBp(), 0, problems);
        atLeast("skills.suprimentoXpBp", skills.suprimentoXpBp(), 0, problems);
        atLeast("skills.suprimentoUnitCostBp", skills.suprimentoUnitCostBp(), 0, problems);
        atLeast("skills.propagandaMinutesPerPoint", skills.propagandaMinutesPerPoint(), 0, problems);
        atLeast("skills.impostosBpPerPoint", skills.impostosBpPerPoint(), 0, problems);
        atLeast("skills.vooRapidoBpPerPoint", skills.vooRapidoBpPerPoint(), 0, problems);
        atLeast("skills.armazemGrandeBpPerPoint", skills.armazemGrandeBpPerPoint(), 0, problems);
        if (skills.passiveMax() == null) {
            problems.add("skills.passiveMax é obrigatório");
            return;
        }
        for (Passive passive : Passive.values()) {
            atLeast("skills.passiveMax." + passive.name(), skills.passiveMax().get(passive), 0, problems);
        }
        if (skills.vooRapidoBpPerPoint() != null && skills.passiveMax().get(Passive.VOO_RAPIDO) != null
                && (long) skills.vooRapidoBpPerPoint() * skills.passiveMax().get(Passive.VOO_RAPIDO) >= 10_000) {
            problems.add("skills.vooRapidoBpPerPoint no máximo zeraria o tempo de viagem");
        }
    }

    private static void validateEconomy(GameRulesFile.Economy economy, GameRulesFile.World world,
            List<String> problems) {
        if (economy == null) {
            problems.add("economy é obrigatório");
            return;
        }
        atLeast("economy.workHpCost", economy.workHpCost(), 1, problems);
        if (world != null && world.maxHp() != null && economy.workHpCost() != null
                && economy.workHpCost() > world.maxHp()) {
            problems.add("economy.workHpCost não pode passar de world.maxHp");
        }
        atLeast("economy.xpPerWork", economy.xpPerWork(), 0, problems);
        atLeast("economy.incomeBonusPerPlayerLevelBp", economy.incomeBonusPerPlayerLevelBp(), 0, problems);
        atLeast("economy.diamondIncomePerFactoryLevel", economy.diamondIncomePerFactoryLevel(), 1, problems);
        atLeast("economy.resourceUnitsPerFactoryLevel", economy.resourceUnitsPerFactoryLevel(), 1, problems);
        atLeast("economy.scientistIncomeBp", economy.scientistIncomeBp(), 0, problems);
        atLeast("economy.scientistProductionBp", economy.scientistProductionBp(), 0, problems);
        atLeast("economy.scientistWarehouseBp", economy.scientistWarehouseBp(), 0, problems);
        atLeast("economy.provinceDailyQuota", economy.provinceDailyQuota(), 1, problems);
        atLeast("economy.warehouseBaseCapacity", economy.warehouseBaseCapacity(), 1, problems);
        atLeast("economy.upgradeDiamondsPerLevel", economy.upgradeDiamondsPerLevel(), 0, problems);
        atLeast("economy.workerSlotsBase", economy.workerSlotsBase(), 0, problems);
        if (economy.factories() == null) {
            problems.add("economy.factories é obrigatório");
            return;
        }
        for (FactoryType type : FactoryType.values()) {
            GameRulesFile.FactoryRule rule = economy.factories().get(type);
            String prefix = "economy.factories." + type.name();
            if (rule == null) {
                problems.add(prefix + " é obrigatório");
                continue;
            }
            atLeast(prefix + ".buildCost", rule.buildCost(), 0, problems);
            atLeast(prefix + ".scientistRequired", rule.scientistRequired(), 0, problems);
        }
    }

    private static void atLeast(String field, Integer value, int min, List<String> problems) {
        if (value == null) {
            problems.add(field + " é obrigatório");
        } else if (value < min) {
            problems.add(field + " precisa ser no mínimo " + min);
        }
    }
}
