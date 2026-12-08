package com.warzation.domain.world;

import java.util.List;

/**
 * Nível e XP (Docs/01, seção 4.2, página Seviye Sistemi da wiki). O XP guardado
 * é o do nível atual. Subir do 1 para o 2 custa {@code first}; cada faixa
 * multiplica o custo por nível até o seu último nível (wiki: ×1,085 até o 80,
 * ×1,30 do 81 ao 90 e ×1,40 do 91 em diante).
 *
 * <p>O arredondamento reproduz a tabela da wiki: na primeira faixa o custo é
 * {@code floor(first × m^(n−1))}; nas seguintes, cada custo é o anterior, já
 * arredondado para baixo, vezes o multiplicador, de novo para baixo.
 */
public final class Progression {

    /** Faixa da curva: vale até {@code toLevel} (nulo = sem fim). */
    public record Band(Integer toLevel, double multiplier) {
    }

    public record Level(int level, long xp) {
    }

    /** Custo que já não se alcança; a curva para de crescer aqui. */
    private static final long CAP = Long.MAX_VALUE / 4;
    private static final int MAX_LEVEL = 1_000;

    private final long[] costs;

    public Progression(long first, List<Band> bands) {
        if (first < 1 || bands.isEmpty()) {
            throw new IllegalArgumentException("Curva de XP inválida");
        }
        costs = new long[MAX_LEVEL + 1];
        costs[1] = first;
        for (int level = 2; level <= MAX_LEVEL; level++) {
            int bandIndex = band(bands, level);
            Band band = bands.get(bandIndex);
            double raw = bandIndex == 0 ? first * Math.pow(band.multiplier(), level - 1)
                    : costs[level - 1] * band.multiplier();
            costs[level] = raw >= CAP ? CAP : (long) Math.floor(raw);
        }
    }

    private static int band(List<Band> bands, int level) {
        for (int i = 0; i < bands.size(); i++) {
            if (bands.get(i).toLevel() == null || level <= bands.get(i).toLevel()) {
                return i;
            }
        }
        return bands.size() - 1;
    }

    /** XP para subir do nível {@code level} para o seguinte. */
    public long xpToNext(int level) {
        return costs[Math.max(1, Math.min(level, MAX_LEVEL))];
    }

    /** XP somado desde o nível 1 até chegar ao nível {@code level}. */
    public long totalTo(int level) {
        long total = 0;
        for (int l = 1; l < level; l++) {
            total += xpToNext(l);
        }
        return total;
    }

    /** Soma XP e sobe quantos níveis couberem. */
    public Level gain(int level, long xp, long amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("XP negativo");
        }
        long current = xp + amount;
        int next = level;
        while (current >= xpToNext(next)) {
            current -= xpToNext(next);
            next++;
        }
        return new Level(next, current);
    }
}
