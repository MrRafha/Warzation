package com.warzation.domain.province;

/**
 * Índice de uma província para um tipo de prédio: de 0 a 10, e {@code top}
 * para o 1º lugar do mundo, o "10+" do Diplomacia.
 */
public record ProvinceIndex(int value, boolean top) {

    public static final ProvinceIndex ZERO = new ProvinceIndex(0, false);

    public String label() {
        return top ? "10+" : Integer.toString(value);
    }
}
