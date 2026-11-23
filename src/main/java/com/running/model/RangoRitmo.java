package com.running.model;

/** Rango de ritmo en s/km: {@code minSegKm} es el más rápido y {@code maxSegKm} el más lento. */
public record RangoRitmo(int minSegKm, int maxSegKm) {

    /** El punto medio del rango, el que se usa para pasar km a minutos y al revés. */
    public double medio() {
        return (minSegKm + maxSegKm) / 2.0;
    }
}
