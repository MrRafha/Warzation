package com.warzation.application.rules;

import com.warzation.domain.economy.FactoryType;
import com.warzation.domain.skill.Passive;
import java.util.Map;

/**
 * Formato de Backend/data/rules/game-rules.json, versão 2 (regras v0 do
 * Docs/01). Campos numéricos são objetos (Integer) para que a ausência seja
 * detectada pelo validador em vez de virar zero silenciosamente. Cada etapa
 * acrescenta a sua seção (trabalho, habilidades, guerra...).
 */
public record GameRulesFile(
        Integer formatVersion,
        Boolean provisional,
        World world,
        Clock clock,
        Player player,
        Travel travel,
        Skills skills,
        Economy economy) {

    /**
     * Com {@code seasonEnabled} falso (Fase A, como no Diplomacia), o mundo não
     * tem fim nem prazo de cadastro; {@code seasonDays} e
     * {@code registrationDays} ficam guardados para a Fase B.
     */
    public record World(
            Boolean seasonEnabled,
            Integer seasonDays,
            Integer registrationDays,
            Integer maxPlayers,
            Integer startingMoney,
            Integer maxHp) {
    }

    /** Virada do dia de cada mundo (Docs/03, prazos). */
    public record Clock(Integer maxCatchUpDays) {
    }

    /**
     * Nível, HP e pílulas (Docs/01, seções 4.2 e 4.3). O XP para subir do nível
     * n é {@code xpPerLevel × n}. O HP regenera {@code hpRegenPerTick} a cada
     * {@code hpTickMinutes}; cada pílula devolve 1 HP.
     */
    public record Player(
            Integer xpPerLevel,
            Integer hpRegenPerTick,
            Integer hpTickMinutes,
            Integer pillCooldownMinutes) {
    }

    /**
     * Fábricas e trabalho (Docs/01, seção 5). Bônus em pontos-base por nível
     * (100 = 1%). Do Diplomacia: custo de trabalho, XP por turno, efeitos do
     * Cientista, custo e requisito das fábricas. Provisórios até serem
     * levantados: renda e produção por nível de fábrica, bônus de nível do
     * jogador, cota, armazém, upgrade e vagas (Docs/01, seção 5).
     */
    public record Economy(
            Integer workHpCost,
            Integer xpPerWork,
            Integer incomeBonusPerPlayerLevelBp,
            Integer diamondIncomePerFactoryLevel,
            Integer resourceUnitsPerFactoryLevel,
            Integer scientistIncomeBp,
            Integer scientistProductionBp,
            Integer scientistWarehouseBp,
            Integer provinceDailyQuota,
            Integer warehouseBaseCapacity,
            Integer upgradeDiamondsPerLevel,
            Integer workerSlotsBase,
            Map<FactoryType, FactoryRule> factories) {
    }

    /**
     * Habilidades e passivas (Docs/01, seção 6). Do Diplomacia: nível máximo,
     * curva do tempo (dobrar o nível multiplica por ~5,7), carreira acadêmica
     * (índice 10 → −20%), efeitos por nível e máximos das passivas.
     * Provisórios: custo por nível, escala do tempo e efeito do Voo Rápido.
     */
    public record Skills(
            Integer maxLevel,
            Integer costPerLevel,
            Integer timeBaseSeconds,
            Integer timeExponentPermille,
            Integer academicReductionPerIndexBp,
            Integer quartelPowerBp,
            Integer quartelCapacityPerLevel,
            Integer tecnicasDamageBp,
            Integer suprimentoXpBp,
            Integer suprimentoUnitCostBp,
            Map<Passive, Integer> passiveMax,
            Integer propagandaMinutesPerPoint,
            Integer impostosBpPerPoint,
            Integer vooRapidoBpPerPoint,
            Integer armazemGrandeBpPerPoint) {
    }

    public record FactoryRule(Integer buildCost, Integer scientistRequired) {
    }

    /** Viagem entre províncias (Docs/01, seção 11): custo e tempo por fronteira cruzada. */
    public record Travel(Integer costPerHop, Integer minutesPerHop) {
    }
}
