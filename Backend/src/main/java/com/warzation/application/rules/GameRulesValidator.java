package com.warzation.application.rules;

import com.warzation.domain.economy.FactoryType;
import com.warzation.domain.province.BuildingType;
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
        validateBuildings(file.buildings(), problems);
        validateEconomy(file.economy(), file.world(), problems);
        validatePolitics(file.politics(), problems);
        validateMilitary(file.military(), problems);
        validatePress(file.press(), problems);
        validateClasses(file.classes(), problems);
        if (file.eventWars() == null) {
            problems.add("eventWars é obrigatório");
        } else {
            atLeast("eventWars.defaultHours", file.eventWars().defaultHours(), 1, problems);
            atLeast("eventWars.maxHours", file.eventWars().maxHours(), 1, problems);
            atLeast("eventWars.defaultXpMultiplier", file.eventWars().defaultXpMultiplier(), 1, problems);
            atLeast("eventWars.maxXpMultiplier", file.eventWars().maxXpMultiplier(), 1, problems);
            if (file.eventWars().defaultHours() != null && file.eventWars().maxHours() != null
                    && file.eventWars().defaultHours() > file.eventWars().maxHours()) {
                problems.add("eventWars.defaultHours não pode passar de eventWars.maxHours");
            }
            if (file.eventWars().defaultXpMultiplier() != null && file.eventWars().maxXpMultiplier() != null
                    && file.eventWars().defaultXpMultiplier() > file.eventWars().maxXpMultiplier()) {
                problems.add("eventWars.defaultXpMultiplier não pode passar de eventWars.maxXpMultiplier");
            }
        }
        if (file.provinceIncome() == null) {
            problems.add("provinceIncome é obrigatório");
        } else {
            atLeast("provinceIncome.unitsPerBonusPercent", file.provinceIncome().unitsPerBonusPercent(), 0, problems);
            atLeast("provinceIncome.marketPercent", file.provinceIncome().marketPercent(), 0, problems);
        }
        if (file.factoryGrowth() == null) {
            problems.add("factoryGrowth é obrigatório");
        } else {
            GameRulesFile.FactoryGrowth growth = file.factoryGrowth();
            atLeast("factoryGrowth.xpPercent", growth.xpPercent(), 0, problems);
            atLeast("factoryGrowth.xpPerLevel", growth.xpPerLevel(), 0, problems);
            atLeast("factoryGrowth.nameMin", growth.nameMin(), 1, problems);
            atLeast("factoryGrowth.nameMax", growth.nameMax(), 1, problems);
            atLeast("factoryGrowth.iconMaxBytes", growth.iconMaxBytes(), 1000, problems);
            if (growth.nameMax() != null && growth.nameMax() > 40) {
                problems.add("factoryGrowth.nameMax vai até 40 (tamanho da coluna)");
            }
        }
        if (file.stateFactories() == null) {
            problems.add("stateFactories é obrigatório");
        } else {
            atLeast("stateFactories.level", file.stateFactories().level(), 1, problems);
            atLeast("stateFactories.workerPercent", file.stateFactories().workerPercent(), 0, problems);
            if (file.stateFactories().workerPercent() != null && file.stateFactories().workerPercent() > 100) {
                problems.add("stateFactories.workerPercent vai de 0 a 100");
            }
            atLeast("stateFactories.resourcePrice", file.stateFactories().resourcePrice(), 0, problems);
        }
        if (file.profile() == null) {
            problems.add("profile é obrigatório");
        } else {
            atLeast("profile.bioMax", file.profile().bioMax(), 0, problems);
            if (file.profile().bioMax() != null && file.profile().bioMax() > 500) {
                problems.add("profile.bioMax não pode passar de 500 (tamanho da coluna)");
            }
            atLeast("profile.historyLimit", file.profile().historyLimit(), 1, problems);
            atLeast("profile.warHistoryLimit", file.profile().warHistoryLimit(), 1, problems);
            atLeast("profile.recentDamageDays", file.profile().recentDamageDays(), 1, problems);
            atLeast("profile.renameDiamonds", file.profile().renameDiamonds(), 0, problems);
            atLeast("profile.photoEveryHours", file.profile().photoEveryHours(), 0, problems);
            atLeast("profile.photoMaxBytes", file.profile().photoMaxBytes(), 1, problems);
            if (file.profile().photoMaxBytes() != null && file.profile().photoMaxBytes() > 2_000_000) {
                problems.add("profile.photoMaxBytes não pode passar de 2000000 (tamanho da coluna)");
            }
        }
        return problems;
    }

    private static void validateClasses(GameRulesFile.Classes classes, List<String> problems) {
        if (classes == null) {
            problems.add("classes é obrigatório");
            return;
        }
        atLeast("classes.changeLockDays", classes.changeLockDays(), 0, problems);
        atLeast("classes.startSkillPoints", classes.startSkillPoints(), 0, problems);
        atLeast("classes.academicStartLevel", classes.academicStartLevel(), 1, problems);
        atLeast("classes.militaryDamageBp", classes.militaryDamageBp(), 0, problems);
        atLeast("classes.bureaucracyDiamondBp", classes.bureaucracyDiamondBp(), 0, problems);
        atLeast("classes.bureaucracyResourceBp", classes.bureaucracyResourceBp(), 0, problems);
        atLeast("classes.academicTimeBp", classes.academicTimeBp(), 0, problems);
        if (classes.academicTimeBp() != null && classes.academicTimeBp() >= 10_000) {
            problems.add("classes.academicTimeBp precisa ser menor que 10000");
        }
        atLeast("classes.rebelDamageBp", classes.rebelDamageBp(), 0, problems);
        atLeast("classes.rebelIndependenceDiamonds", classes.rebelIndependenceDiamonds(), 0, problems);
    }

    private static void validatePress(GameRulesFile.Press press, List<String> problems) {
        if (press == null) {
            problems.add("press é obrigatório");
            return;
        }
        atLeast("press.articleCooldownMinutes", press.articleCooldownMinutes(), 0, problems);
        atLeast("press.articleMinCooldownMinutes", press.articleMinCooldownMinutes(), 0, problems);
        atLeast("press.titleMin", press.titleMin(), 1, problems);
        atLeast("press.titleMax", press.titleMax(), 1, problems);
        atLeast("press.bodyMin", press.bodyMin(), 1, problems);
        atLeast("press.bodyMax", press.bodyMax(), 1, problems);
        atLeast("press.voteHours", press.voteHours(), 1, problems);
        atLeast("press.commentMax", press.commentMax(), 1, problems);
        atLeast("press.prizeMinChars", press.prizeMinChars(), 0, problems);
        atLeast("press.prizeDiamonds", press.prizeDiamonds(), 0, problems);
        atLeast("press.prizeTopDiamonds", press.prizeTopDiamonds(), 0, problems);
        atLeast("press.pageSize", press.pageSize(), 1, problems);
        atLeast("press.newspaperMinLevel", press.newspaperMinLevel(), 1, problems);
        atLeast("press.newspaperCost", press.newspaperCost(), 0, problems);
        atLeast("press.newspaperNameMin", press.newspaperNameMin(), 1, problems);
        atLeast("press.newspaperNameMax", press.newspaperNameMax(), 1, problems);
        atLeast("press.newspaperSloganMax", press.newspaperSloganMax(), 0, problems);
        atLeast("press.newspaperInviteDays", press.newspaperInviteDays(), 1, problems);
        atLeast("press.newspaperSubscribeMinLevel", press.newspaperSubscribeMinLevel(), 1, problems);
        atLeast("press.newspaperDailyPosts", press.newspaperDailyPosts(), 1, problems);
        atLeast("press.newspaperChiefSlots", press.newspaperChiefSlots(), 0, problems);
        atLeast("press.newspaperEditorSlots", press.newspaperEditorSlots(), 0, problems);
        atLeast("press.newspaperColumnistSlots", press.newspaperColumnistSlots(), 0, problems);
        atLeast("press.newspaperReporterSlots", press.newspaperReporterSlots(), 0, problems);
        atLeast("press.newspaperAdMinPrice", press.newspaperAdMinPrice(), 1, problems);
        atLeast("press.newspaperAdMaxPrice", press.newspaperAdMaxPrice(), 1, problems);
        atLeast("press.newspaperAdTextMax", press.newspaperAdTextMax(), 1, problems);
        atLeast("press.newspaperAdMaxActive", press.newspaperAdMaxActive(), 1, problems);
        if (press.newspaperAdHours() == null || press.newspaperAdHours().isEmpty()
                || press.newspaperAdHours().stream().anyMatch(h -> h == null || h < 1)) {
            problems.add("press.newspaperAdHours: uma lista de horas, cada uma 1 ou mais");
        }
        atLeast("press.newspaperSalaryMax", press.newspaperSalaryMax(), 0, problems);
        atLeast("press.newspaperMoveCost", press.newspaperMoveCost(), 0, problems);
        atLeast("press.newspaperMoveSealedCost", press.newspaperMoveSealedCost(), 0, problems);
        atLeast("press.newspaperMoveDays", press.newspaperMoveDays(), 0, problems);
        atLeast("press.partyPressMinDays", press.partyPressMinDays(), 0, problems);
        atLeast("press.partyPressMaxPosts", press.partyPressMaxPosts(), 1, problems);
        if (press.languages() == null || press.languages().isEmpty()) {
            problems.add("press.languages precisa de ao menos um idioma");
        } else if (press.prizeLanguages() == null || !press.languages().containsAll(press.prizeLanguages())) {
            problems.add("press.prizeLanguages é obrigatório e precisa estar em press.languages");
        }
        if (press.voteLevels() == null || press.voteWeights() == null || press.voteLevels().isEmpty()
                || press.voteLevels().size() != press.voteWeights().size()) {
            problems.add("press.voteLevels e press.voteWeights precisam ter o mesmo tamanho, maior que zero");
        } else if (press.voteLevels().get(0) != 1) {
            problems.add("press.voteLevels precisa começar no nível 1");
        }
    }

    private static void validateMilitary(GameRulesFile.Military military, List<String> problems) {
        if (military == null) {
            problems.add("military é obrigatório");
            return;
        }
        atLeast("military.baseCapacity", military.baseCapacity(), 1, problems);
        atLeast("military.warPreparationMinutes", military.warPreparationMinutes(), 0, problems);
        atLeast("military.warHours", military.warHours(), 1, problems);
        atLeast("military.freeAttackMinutes", military.freeAttackMinutes(), 1, problems);
        atLeast("military.attackHpCost", military.attackHpCost(), 0, problems);
        atLeast("military.minRawPower", military.minRawPower(), 0, problems);
        atLeast("military.levelDamageBp", military.levelDamageBp(), 0, problems);
        atLeast("military.defenseMinisterBp", military.defenseMinisterBp(), 0, problems);
        atLeast("military.xpDamageDivisor", military.xpDamageDivisor(), 1, problems);
        atLeast("military.xpMin", military.xpMin(), 0, problems);
        atLeast("military.casualtyChancePercent", military.casualtyChancePercent(), 0, problems);
        atLeast("military.casualtyBp", military.casualtyBp(), 0, problems);
        atLeast("military.lootPercent", military.lootPercent(), 0, problems);
        atLeast("military.peaceDaysAfterIndependence", military.peaceDaysAfterIndependence(), 0, problems);
        atLeast("military.autoHours", military.autoHours(), 1, problems);
        atLeast("military.autoNormalMinutes", military.autoNormalMinutes(), 1, problems);
        atLeast("military.autoFocusMinutes", military.autoFocusMinutes(), 1, problems);
        atLeast("military.operationDays", military.operationDays(), 1, problems);
        atLeast("military.operationHitMinutes", military.operationHitMinutes(), 1, problems);
        atLeast("military.happinessTaxPercent", military.happinessTaxPercent(), 0, problems);
        atLeast("military.happinessAttackPenalty", military.happinessAttackPenalty(), 0, problems);
        atLeast("military.happinessDefensePenalty", military.happinessDefensePenalty(), 0, problems);
        atLeast("military.happinessPrestigeDivisor", military.happinessPrestigeDivisor(), 1, problems);
        atLeast("military.happinessPrestigeMax", military.happinessPrestigeMax(), 0, problems);
        atLeast("military.happinessMajorityBonus", military.happinessMajorityBonus(), 0, problems);
        atLeast("military.revoltBelow", military.revoltBelow(), 0, problems);
        atLeast("military.revoltPreparationMinutes", military.revoltPreparationMinutes(), 0, problems);
        atLeast("military.revoltCooldownDays", military.revoltCooldownDays(), 0, problems);
        atLeast("military.revoltWarBlockHours", military.revoltWarBlockHours(), 0, problems);
        atLeast("military.revoltMonarchyPrestige", military.revoltMonarchyPrestige(), 0, problems);
        atLeast("military.prestigeHappyAt", military.prestigeHappyAt(), 0, problems);
        atLeast("military.prestigeHappyPoints", military.prestigeHappyPoints(), 0, problems);
        atLeast("military.prestigeUnhappyBelow", military.prestigeUnhappyBelow(), 0, problems);
        atLeast("military.prestigeUnhappyPenalty", military.prestigeUnhappyPenalty(), 0, problems);
        atLeast("military.independenceIndexBelow", military.independenceIndexBelow(), 0, problems);
        atLeast("military.independenceSignatures", military.independenceSignatures(), 1, problems);
        atLeast("military.independenceMinLevel", military.independenceMinLevel(), 0, problems);
        atLeast("military.independenceAccountDays", military.independenceAccountDays(), 0, problems);
        atLeast("military.independenceDiamonds", military.independenceDiamonds(), 0, problems);
        atLeast("military.independenceOpenHours", military.independenceOpenHours(), 1, problems);
        atLeast("military.independencePreparationMinutes", military.independencePreparationMinutes(), 0, problems);
        atLeast("military.independenceCooldownDays", military.independenceCooldownDays(), 0, problems);
        atLeast("military.independencePrize", military.independencePrize(), 0, problems);
        atLeast("military.independenceMottoMax", military.independenceMottoMax(), 1, problems);
        if (military.independenceDistanceKm() == null || military.independenceDistanceBp() == null
                || military.independenceDistanceBp().size() != military.independenceDistanceKm().size() + 1) {
            problems.add("military.independenceDistanceBp precisa de uma faixa a mais que independenceDistanceKm");
        }
        if (military.units() == null || military.startingUnits() == null) {
            problems.add("military.units e military.startingUnits são obrigatórios");
            return;
        }
        for (com.warzation.domain.military.UnitType type : com.warzation.domain.military.UnitType.values()) {
            GameRulesFile.UnitRule unit = military.units().get(type);
            if (unit == null || unit.resources() == null) {
                problems.add("military.units." + type + " é obrigatório, com resources");
                continue;
            }
            atLeast("military.units." + type + ".power", unit.power(), 1, problems);
            atLeast("military.units." + type + ".money", unit.money(), 0, problems);
            atLeast("military.units." + type + ".quartelLevel", unit.quartelLevel(), 0, problems);
        }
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
        if (player.xpFirstLevel() == null || player.xpFirstLevel() < 1 || player.xpBands() == null
                || player.xpBands().isEmpty()
                || player.xpBands().get(player.xpBands().size() - 1).toLevel() != null
                || player.xpBands().stream().anyMatch(b -> b.multiplier() == null || b.multiplier() < 1)) {
            problems.add("player.xpFirstLevel/xpBands: curva inválida (multiplicadores ≥ 1, a última faixa sem toLevel)");
        }
        atLeast("player.hpTickMinutes", player.hpTickMinutes(), 1, problems);
        atLeast("player.pillCooldownMinutes", player.pillCooldownMinutes(), 0, problems);
        atLeast("player.xpHistoryHours", player.xpHistoryHours(), 1, problems);
        java.util.Set<String> kinds = java.util.Set.of("TRABALHO", "GUERRA", "IMPRENSA");
        if (player.dailyTasks() == null || player.dailyTasks().isEmpty()) {
            problems.add("player.dailyTasks: a lista de missões diárias é obrigatória");
        } else {
            java.util.Set<String> keys = new java.util.HashSet<>();
            for (GameRulesFile.DailyTask task : player.dailyTasks()) {
                if (task.key() == null || !keys.add(task.key()) || !kinds.contains(task.kind())
                        || task.goal() == null || task.goal() < 1 || task.money() == null || task.money() < 0
                        || task.xp() == null || task.xp() < 0 || task.diamonds() == null || task.diamonds() < 0
                        || task.minLevel() == null || task.minLevel() < 1) {
                    problems.add("player.dailyTasks: missão inválida " + task.key());
                }
            }
        }
        java.util.List<String> steps = java.util.List.of("TRABALHAR", "OPERACAO", "PARTIDO", "EXPLORAR", "ARTIGO",
                "HABILIDADE");
        if (player.starterTasks() == null
                || !player.starterTasks().stream().map(GameRulesFile.StarterTask::key).toList().equals(steps)
                || player.starterTasks().stream().anyMatch(t -> t.money() == null || t.money() < 0
                        || t.diamonds() == null || t.diamonds() < 0)) {
            problems.add("player.starterTasks: as 6 tarefas de início, nesta ordem: " + steps);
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

    private static void validatePolitics(GameRulesFile.Politics politics, List<String> problems) {
        if (politics == null) {
            problems.add("politics é obrigatório");
            return;
        }
        atLeast("politics.partyFoundLevel", politics.partyFoundLevel(), 1, problems);
        atLeast("politics.partyNameMin", politics.partyNameMin(), 1, problems);
        atLeast("politics.partyNameMax", politics.partyNameMax(), 1, problems);
        if (politics.partyNameMax() != null && politics.partyNameMax() > 50) {
            problems.add("politics.partyNameMax não pode passar de 50 (tamanho da coluna)");
        }
        if (politics.partyNameMin() != null && politics.partyNameMax() != null
                && politics.partyNameMin() > politics.partyNameMax()) {
            problems.add("politics.partyNameMin não pode passar de politics.partyNameMax");
        }
        atLeast("politics.partyAcronymMax", politics.partyAcronymMax(), 1, problems);
        if (politics.partyAcronymMax() != null && politics.partyAcronymMax() > 5) {
            problems.add("politics.partyAcronymMax não pode passar de 5 (tamanho da coluna)");
        }
        atLeast("politics.partyManifestoMax", politics.partyManifestoMax(), 0, problems);
        if (politics.partyManifestoMax() != null && politics.partyManifestoMax() > 500) {
            problems.add("politics.partyManifestoMax não pode passar de 500 (tamanho da coluna)");
        }
        if (politics.partyMinDonation() == null || politics.partyMinDonation() < 1) {
            problems.add("politics.partyMinDonation precisa ser pelo menos 1");
        }
        atLeast("politics.partyDissolveShareDays", politics.partyDissolveShareDays(), 0, problems);
        atLeast("politics.voteLevel", politics.voteLevel(), 1, problems);
        atLeast("politics.seatLevel", politics.seatLevel(), 1, problems);
        atLeast("politics.electionCandidacyHours", politics.electionCandidacyHours(), 0, problems);
        atLeast("politics.electionVotingHours", politics.electionVotingHours(), 1, problems);
        atLeast("politics.electionIntervalDays", politics.electionIntervalDays(), 1, problems);
        atLeast("politics.billVotingHours", politics.billVotingHours(), 1, problems);
        atLeast("politics.billTitleMax", politics.billTitleMax(), 1, problems);
        if (politics.billTitleMax() != null && politics.billTitleMax() > 100) {
            problems.add("politics.billTitleMax não pode passar de 100 (tamanho da coluna)");
        }
        atLeast("politics.billDescriptionMax", politics.billDescriptionMax(), 1, problems);
        if (politics.billDescriptionMax() != null && politics.billDescriptionMax() > 1000) {
            problems.add("politics.billDescriptionMax não pode passar de 1000 (tamanho da coluna)");
        }
        if (politics.parliamentSizes() == null || politics.parliamentSizes().isEmpty()
                || politics.parliamentSizes().stream().anyMatch(n -> n == null || n < 1)) {
            problems.add("politics.parliamentSizes precisa de tamanhos positivos");
        }
        atLeast("politics.stateNameMin", politics.stateNameMin(), 1, problems);
        atLeast("politics.stateNameMax", politics.stateNameMax(), 1, problems);
        if (politics.stateNameMax() != null && politics.stateNameMax() > 100) {
            problems.add("politics.stateNameMax não pode passar de 100 (tamanho da coluna)");
        }
        if (politics.partySalaryMax() == null || politics.partySalaryMax() < 0) {
            problems.add("politics.partySalaryMax precisa ser pelo menos 0");
        }
        atLeast("politics.partyEliteDays", politics.partyEliteDays(), 0, problems);
        atLeast("politics.partyEliteLevel", politics.partyEliteLevel(), 1, problems);
        atLeast("politics.partyDiamondsPerElite", politics.partyDiamondsPerElite(), 0, problems);
        atLeast("politics.partyInactiveDays", politics.partyInactiveDays(), 1, problems);
        atLeast("politics.stateSalaryProvinceBase", politics.stateSalaryProvinceBase(), 0, problems);
        atLeast("politics.stateSalaryPerIndexPoint", politics.stateSalaryPerIndexPoint(), 0, problems);
        atLeast("politics.stateSalaryGovernorPercent", politics.stateSalaryGovernorPercent(), 0, problems);
        atLeast("politics.stateSalaryHeadPercent", politics.stateSalaryHeadPercent(), 0, problems);
        atLeast("politics.stateSalaryCabinetPercent", politics.stateSalaryCabinetPercent(), 0, problems);
        if (politics.stateSalaryGovernorPercent() != null && politics.stateSalaryGovernorPercent() > 100) {
            problems.add("politics.stateSalaryGovernorPercent não pode passar de 100");
        }
        if (politics.stateSalaryHeadPercent() != null && politics.stateSalaryCabinetPercent() != null
                && politics.stateSalaryHeadPercent() + politics.stateSalaryCabinetPercent() > 100) {
            problems.add("politics.stateSalaryHeadPercent + stateSalaryCabinetPercent não pode passar de 100");
        }
        if (politics.partyBuildingCosts() == null || politics.partyBuildingCosts().isEmpty()
                || politics.partyBuildingCosts().stream().anyMatch(c -> c == null || c < 0)) {
            problems.add("politics.partyBuildingCosts precisa de um custo (0 ou mais) por nível");
        } else if (politics.partyBuildingHours() == null
                || politics.partyBuildingHours().size() != politics.partyBuildingCosts().size()
                || politics.partyBuildingHours().stream().anyMatch(h -> h == null || h < 0)) {
            problems.add("politics.partyBuildingHours precisa de um tempo (0 ou mais) por nível de partyBuildingCosts");
        }
        atLeast("politics.partyMaintenancePermille", politics.partyMaintenancePermille(), 0, problems);
        atLeast("politics.partyBonusDays", politics.partyBonusDays(), 0, problems);
        atLeast("politics.partyXpBpPerLevel", politics.partyXpBpPerLevel(), 0, problems);
        atLeast("politics.partyDamageBpPerLevel", politics.partyDamageBpPerLevel(), 0, problems);
        atLeast("politics.partyTravelBpPerLevel", politics.partyTravelBpPerLevel(), 0, problems);
        if (politics.partyTravelBpPerLevel() != null && politics.partyBuildingCosts() != null
                && (long) politics.partyTravelBpPerLevel() * politics.partyBuildingCosts().size() >= 10_000) {
            problems.add("politics.partyTravelBpPerLevel no nível máximo zeraria o tempo de viagem");
        }
        atLeast("politics.partyHqMoveDays", politics.partyHqMoveDays(), 0, problems);
        if (politics.partyHqMoveCostSameCountry() == null || politics.partyHqMoveCostSameCountry() < 0
                || politics.partyHqMoveCostOtherCountry() == null || politics.partyHqMoveCostOtherCountry() < 0) {
            problems.add("politics.partyHqMoveCost* precisam ser pelo menos 0");
        }
        atLeast("politics.formLockDays", politics.formLockDays(), 0, problems);
        atLeast("politics.returnedBillMinPercent", politics.returnedBillMinPercent(), 0, problems);
        atLeast("politics.officeCandidateLevel", politics.officeCandidateLevel(), 1, problems);
        atLeast("politics.officeCandidateAccountDays", politics.officeCandidateAccountDays(), 0, problems);
        atLeast("politics.stateSalaryPrimeMinisterPercent", politics.stateSalaryPrimeMinisterPercent(), 0, problems);
        atLeast("politics.stateSalaryPresidentPercent", politics.stateSalaryPresidentPercent(), 0, problems);
        atLeast("politics.monarchRegentHours", politics.monarchRegentHours(), 1, problems);
        atLeast("politics.monarchInactiveDays", politics.monarchInactiveDays(), 1, problems);
        atLeast("politics.prestigeVotedPoints", politics.prestigeVotedPoints(), 0, problems);
        atLeast("politics.prestigeIdlePenalty", politics.prestigeIdlePenalty(), 0, problems);
        atLeast("politics.titleDukes", politics.titleDukes(), 0, problems);
        atLeast("politics.titleCounts", politics.titleCounts(), 0, problems);
        atLeast("politics.titleBarons", politics.titleBarons(), 0, problems);
        atLeast("politics.stateSalaryMonarchMinPercent", politics.stateSalaryMonarchMinPercent(), 0, problems);
        if (politics.stateSalaryMonarchMaxPercent() == null || politics.stateSalaryMonarchMinPercent() == null
                || politics.stateSalaryMonarchMaxPercent() < politics.stateSalaryMonarchMinPercent()
                || (politics.stateSalaryHeadPercent() != null
                        && politics.stateSalaryMonarchMaxPercent() > politics.stateSalaryHeadPercent())) {
            problems.add("politics.stateSalaryMonarchMaxPercent vai do mínimo do monarca até stateSalaryHeadPercent");
        }
        atLeast("politics.dictatorshipCountryAgeDays", politics.dictatorshipCountryAgeDays(), 0, problems);
        atLeast("politics.dictatorshipSalaryPercent", politics.dictatorshipSalaryPercent(), 0, problems);
        atLeast("politics.dictatorshipSalaryAfterDays", politics.dictatorshipSalaryAfterDays(), 0, problems);
        atLeast("politics.provinceTransferApprovalHours", politics.provinceTransferApprovalHours(), 1, problems);
        atLeast("politics.provinceTransferLockHours", politics.provinceTransferLockHours(), 0, problems);
        atLeast("politics.chatMessageMax", politics.chatMessageMax(), 1, problems);
        atLeast("politics.chatCooldownSeconds", politics.chatCooldownSeconds(), 0, problems);
        atLeast("politics.chatHistory", politics.chatHistory(), 1, problems);
        atLeast("politics.announcementMax", politics.announcementMax(), 1, problems);
        atLeast("politics.privateMessageMax", politics.privateMessageMax(), 1, problems);
        atLeast("politics.inboxHistory", politics.inboxHistory(), 1, problems);
        atLeast("politics.stateMessageMax", politics.stateMessageMax(), 1, problems);
        atLeast("politics.stateMessageIntervalHours", politics.stateMessageIntervalHours(), 1, problems);
        atLeast("politics.foundingDelayHours", politics.foundingDelayHours(), 0, problems);
        atLeast("politics.foundingVotingHours", politics.foundingVotingHours(), 1, problems);
        atLeast("politics.foundingRetryDays", politics.foundingRetryDays(), 1, problems);
        atLeast("politics.independentParliamentSize", politics.independentParliamentSize(), 1, problems);
        atLeast("politics.visaMaxApproved", politics.visaMaxApproved(), 1, problems);
        atLeast("politics.bordersFeePerProvince", politics.bordersFeePerProvince(), 0, problems);
        if (politics.ideologies() == null || politics.ideologies().isEmpty()) {
            problems.add("politics.ideologies é obrigatório");
        } else if (politics.ideologies().stream().anyMatch(i -> i == null || i.isBlank() || i.length() > 20)) {
            problems.add("politics.ideologies: cada ideologia tem de 1 a 20 caracteres");
        }
    }

    private static void validateBuildings(GameRulesFile.Buildings buildings, List<String> problems) {
        if (buildings == null) {
            problems.add("buildings é obrigatório");
            return;
        }
        if (buildings.types() == null) {
            problems.add("buildings.types é obrigatório");
        } else {
            for (BuildingType type : BuildingType.values()) {
                GameRulesFile.BuildingRule rule = buildings.types().get(type);
                String prefix = "buildings.types." + type.name();
                if (rule == null) {
                    problems.add(prefix + " é obrigatório");
                    continue;
                }
                atLeast(prefix + ".money", rule.money(), 0, problems);
                if (rule.resources() == null) {
                    problems.add(prefix + ".resources é obrigatório");
                } else {
                    rule.resources().forEach((resource, amount) ->
                            atLeast(prefix + ".resources." + resource.name(), amount, 0, problems));
                }
            }
        }
        atLeast("buildings.priceStepPercent", buildings.priceStepPercent(), 0, problems);
        atLeast("buildings.priceStepEvery", buildings.priceStepEvery(), 1, problems);
        atLeast("buildings.maxPerAction", buildings.maxPerAction(), 1, problems);
        atLeast("buildings.indexBandPercent", buildings.indexBandPercent(), 1, problems);
        atLeast("buildings.indexMinBandSize", buildings.indexMinBandSize(), 0, problems);
        atLeast("buildings.educationBpPerPoint", buildings.educationBpPerPoint(), 0, problems);
        atLeast("buildings.educationTopBp", buildings.educationTopBp(), 0, problems);
        atLeast("buildings.educationMaxBp", buildings.educationMaxBp(), 0, problems);
        if (buildings.educationMaxBp() != null && buildings.educationMaxBp() >= 10_000) {
            problems.add("buildings.educationMaxBp precisa ser menor que 10000 (100%)");
        }
        atLeast("buildings.militaryBpPerPoint", buildings.militaryBpPerPoint(), 0, problems);
        atLeast("buildings.militaryTopBp", buildings.militaryTopBp(), 0, problems);
        atLeast("buildings.developmentDiamondBpPerPoint", buildings.developmentDiamondBpPerPoint(), 0, problems);
        atLeast("buildings.developmentDiamondTopBp", buildings.developmentDiamondTopBp(), 0, problems);
        atLeast("buildings.developmentResourceBpPerPoint", buildings.developmentResourceBpPerPoint(), 0, problems);
        atLeast("buildings.developmentResourceTopBp", buildings.developmentResourceTopBp(), 0, problems);
        atLeast("buildings.healthRegenTop", buildings.healthRegenTop(), 1, problems);
        if (buildings.healthRegenByIndex() == null || buildings.healthRegenByIndex().size() != 11) {
            problems.add("buildings.healthRegenByIndex precisa ter 11 valores (índices 0 a 10)");
        } else {
            for (int i = 0; i < 11; i++) {
                atLeast("buildings.healthRegenByIndex[" + i + "]", buildings.healthRegenByIndex().get(i), 1, problems);
            }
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
        atLeast("economy.workXpBase", economy.workXpBase(), 0, problems);
        atLeast("economy.workXpPerFactoryLevel", economy.workXpPerFactoryLevel(), 0, problems);
        atLeast("economy.workXpPercent", economy.workXpPercent(), 1, problems);
        atLeast("economy.incomeBonusPerPlayerLevelBp", economy.incomeBonusPerPlayerLevelBp(), 0, problems);
        atLeast("economy.diamondBase", economy.diamondBase(), 1, problems);
        atLeast("economy.diamondBaseGrowthBp", economy.diamondBaseGrowthBp(), 0, problems);
        atLeast("economy.diamondBaseMaxLevel", economy.diamondBaseMaxLevel(), 1, problems);
        atLeast("economy.diamondsPerTurn", economy.diamondsPerTurn(), 0, problems);
        atLeast("economy.provinceDailyDiamondQuota", economy.provinceDailyDiamondQuota(), 0, problems);
        atLeast("economy.resourceUnitsPerFactoryLevel", economy.resourceUnitsPerFactoryLevel(), 1, problems);
        atLeast("economy.scientistIncomeBp", economy.scientistIncomeBp(), 0, problems);
        atLeast("economy.scientistProductionBp", economy.scientistProductionBp(), 0, problems);
        atLeast("economy.scientistWarehouseBp", economy.scientistWarehouseBp(), 0, problems);
        atLeast("economy.provinceDailyQuota", economy.provinceDailyQuota(), 1, problems);
        atLeast("economy.warehouseBaseCapacity", economy.warehouseBaseCapacity(), 1, problems);
        atLeast("economy.warehousePerPlayerLevel", economy.warehousePerPlayerLevel(), 0, problems);
        atLeast("economy.upgradeDiamondsPerLevel", economy.upgradeDiamondsPerLevel(), 0, problems);
        atLeast("economy.workerSlotsBase", economy.workerSlotsBase(), 0, problems);
        atLeast("economy.marketCooldownMinutes", economy.marketCooldownMinutes(), 0, problems);
        atLeast("economy.marketMinPrice", economy.marketMinPrice(), 1, problems);
        atLeast("economy.marketMaxPrice", economy.marketMaxPrice(), 1, problems);
        atLeast("economy.marketMaxUnits", economy.marketMaxUnits(), 1, problems);
        atLeast("economy.marketChartMinutes", economy.marketChartMinutes(), 1, problems);
        atLeast("economy.marketChartTop", economy.marketChartTop(), 1, problems);
        atLeast("economy.marketChartDays", economy.marketChartDays(), 1, problems);
        atLeast("economy.transferMinLevel", economy.transferMinLevel(), 1, problems);
        atLeast("economy.transferMin", economy.transferMin(), 1, problems);
        atLeast("economy.transferHistoryHours", economy.transferHistoryHours(), 1, problems);
        atLeast("economy.diamondLotSize", economy.diamondLotSize(), 1, problems);
        atLeast("economy.diamondLotMinLevel", economy.diamondLotMinLevel(), 1, problems);
        atLeast("economy.diamondLotMinBid", economy.diamondLotMinBid(), 1, problems);
        atLeast("economy.factoryAuctionMinFactoryLevel", economy.factoryAuctionMinFactoryLevel(), 1, problems);
        atLeast("economy.factoryAuctionBidLevel", economy.factoryAuctionBidLevel(), 1, problems);
        atLeast("economy.factoryAuctionHourUtc", economy.factoryAuctionHourUtc(), 0, problems);
        if (economy.factoryAuctionHourUtc() != null && economy.factoryAuctionHourUtc() > 23) {
            problems.add("economy.factoryAuctionHourUtc: de 0 a 23");
        }
        atLeast("economy.factoryAuctionPerDay", economy.factoryAuctionPerDay(), 1, problems);
        atLeast("economy.factoryAuctionHours", economy.factoryAuctionHours(), 1, problems);
        atLeast("economy.factoryAuctionExtendMinutes", economy.factoryAuctionExtendMinutes(), 0, problems);
        atLeast("economy.factoryAuctionRaisePercent", economy.factoryAuctionRaisePercent(), 1, problems);
        atLeast("economy.factoryAuctionFeePercent", economy.factoryAuctionFeePercent(), 0, problems);
        atLeast("economy.factoryAuctionResaleDays", economy.factoryAuctionResaleDays(), 0, problems);
        atLeast("economy.factoryAuctionMinBidPerLevel", economy.factoryAuctionMinBidPerLevel(), 1, problems);
        if (economy.transferMax() == null) {
            problems.add("economy.transferMax é obrigatório");
        } else if (economy.transferMin() != null && economy.transferMax() < economy.transferMin()) {
            problems.add("economy.transferMax deve ser maior ou igual a transferMin");
        }
        if (economy.marketMinPrice() != null && economy.marketMaxPrice() != null
                && economy.marketMaxPrice() < economy.marketMinPrice()) {
            problems.add("economy.marketMaxPrice deve ser maior ou igual a marketMinPrice");
        }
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
