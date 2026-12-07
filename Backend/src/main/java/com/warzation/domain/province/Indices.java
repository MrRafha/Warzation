package com.warzation.domain.province;

import java.util.HashMap;
import java.util.Map;

/**
 * Índices como ranking do mundo pela quantidade de prédios do tipo (Docs/01,
 * seção 7.1). Só entram as províncias com pelo menos um prédio. O 1º lugar
 * fica com 10+; as faixas seguintes de {@code bandPercent}% das províncias
 * ficam com 10, 9, ... até 1. No empate, todas ficam com o rank pior.
 * {@code minBandSize} (0 = como no original) garante um mínimo de províncias
 * por faixa, para suavizar mundos pequenos.
 */
public final class Indices {

    private Indices() {
    }

    public static Map<String, ProvinceIndex> rank(Map<String, Integer> counts, int bandPercent) {
        return rank(counts, bandPercent, 0);
    }

    public static Map<String, ProvinceIndex> rank(Map<String, Integer> counts, int bandPercent, int minBandSize) {
        Map<String, ProvinceIndex> result = new HashMap<>();
        long ranked = counts.values().stream().filter(count -> count > 0).count();
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            int count = entry.getValue();
            if (count <= 0) {
                result.put(entry.getKey(), ProvinceIndex.ZERO);
                continue;
            }
            // Rank pior no empate: quantas províncias têm pelo menos tantos prédios.
            long rank = counts.values().stream().filter(other -> other >= count).count();
            result.put(entry.getKey(), indexOf(rank, ranked, bandPercent, minBandSize));
        }
        return result;
    }

    /** Índice da posição {@code rank} (1 = melhor) entre {@code ranked} províncias. */
    static ProvinceIndex indexOf(long rank, long ranked, int bandPercent, int minBandSize) {
        if (rank == 1) {
            return new ProvinceIndex(10, true);
        }
        // Faixas de bandPercent% de 'ranked' depois do 1º: ceil((rank-1) / (ranked × bandPercent / 100)),
        // com tamanho mínimo de minBandSize províncias (conta em centésimos, sem ponto flutuante).
        long bandSizeHundredths = Math.max(ranked * bandPercent, 100L * minBandSize);
        long band = ceilDiv((rank - 1) * 100, bandSizeHundredths);
        return new ProvinceIndex((int) Math.max(1, 11 - band), false);
    }

    private static long ceilDiv(long a, long b) {
        return (a + b - 1) / b;
    }
}
