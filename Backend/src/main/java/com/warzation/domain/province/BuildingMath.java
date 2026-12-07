package com.warzation.domain.province;

/**
 * Preço dos prédios (Docs/01, seção 7.1): o N-ésimo prédio do tipo na
 * província custa {@code base × (1 + step% × ⌊(N−1) ÷ every⌋)}.
 */
public final class BuildingMath {

    private BuildingMath() {
    }

    /** Preço do N-ésimo prédio. */
    public static long priceOf(long base, int n, int stepPercent, int every) {
        long steps = (n - 1) / every;
        return base * (100 + stepPercent * steps) / 100;
    }

    /** Soma do preço dos prédios {@code existing+1} até {@code existing+count}. */
    public static long total(long base, int existing, int count, int stepPercent, int every) {
        long sum = 0;
        for (int n = existing + 1; n <= existing + count; n++) {
            sum += priceOf(base, n, stepPercent, every);
        }
        return sum;
    }
}
