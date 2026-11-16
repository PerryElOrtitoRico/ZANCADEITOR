package com.running.service.calculo;

/**
 * Un nivel (1 a 3) de un plan: semanas por fase, carga semanal inicial y de pico (en minutos) y el nivel de la
 * salida LARGA del domingo al empezar y en su máximo. Con {@code largaMaxima} 0 el plan no tiene larga propia:
 * el domingo recibe su parte de la carga, como los demás días.
 */
public record NivelPlan(int base, int pico, int taper, int cargaInicial, int cargaPico, int largaInicial,
                        int largaMaxima) {

    /** Un nivel sin larga propia. */
    public NivelPlan(int base, int pico, int taper, int cargaInicial, int cargaPico) {
        this(base, pico, taper, cargaInicial, cargaPico, 0, 0);
    }
}
