package com.warzation.application.rules;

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
        Travel travel) {

    /** Temporada e entrada de jogadores (Docs/01, seção 2). */
    public record World(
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

    /** Viagem entre províncias (Docs/01, seção 11): custo e tempo por fronteira cruzada. */
    public record Travel(Integer costPerHop, Integer minutesPerHop) {
    }
}
