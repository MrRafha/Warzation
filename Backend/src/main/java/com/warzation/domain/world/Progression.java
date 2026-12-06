package com.warzation.domain.world;

/**
 * Nível e XP (Docs/01, seção 4.2). O XP guardado é o do nível atual; para
 * subir do nível n são precisos {@code xpPerLevel × n}.
 */
public final class Progression {

    private Progression() {
    }

    public record Level(int level, long xp) {
    }

    public static long xpToNext(int level, int xpPerLevel) {
        return (long) xpPerLevel * level;
    }

    /** Soma XP e sobe quantos níveis couberem. */
    public static Level gain(int level, long xp, long amount, int xpPerLevel) {
        if (amount < 0) {
            throw new IllegalArgumentException("XP negativo");
        }
        long current = xp + amount;
        int next = level;
        while (current >= xpToNext(next, xpPerLevel)) {
            current -= xpToNext(next, xpPerLevel);
            next++;
        }
        return new Level(next, current);
    }
}
