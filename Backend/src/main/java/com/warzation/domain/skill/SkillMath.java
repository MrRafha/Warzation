package com.warzation.domain.skill;

/** Custo e tempo para subir uma habilidade (Docs/01, seção 6.1). */
public final class SkillMath {

    private SkillMath() {
    }

    /** Custo para subir ao nível {@code level}: cresce linear. */
    public static long cost(long costPerLevel, int level) {
        return costPerLevel * level;
    }

    /**
     * Tempo, em segundos de jogo, para subir ao nível {@code level}:
     * {@code base × level^expoente}. Com expoente 2,511, dobrar o nível
     * multiplica o tempo por ~5,7, como no Diplomacia.
     */
    public static long seconds(long baseSeconds, int exponentPermille, int level) {
        return Math.round(baseSeconds * Math.pow(level, exponentPermille / 1000.0));
    }

    /** Aplica uma redução em pontos-base (carreira acadêmica), sem passar de 100%. */
    public static long reduced(long seconds, long reductionBp) {
        long kept = Math.max(0, 10_000 - reductionBp);
        return seconds * kept / 10_000;
    }
}
