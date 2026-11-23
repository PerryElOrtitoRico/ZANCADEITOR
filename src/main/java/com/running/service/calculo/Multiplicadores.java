package com.running.service.calculo;

import com.running.model.Fase;

/** Cuántas veces la distancia de la carrera se corre por semana en cada fase. */
public record Multiplicadores(double base, double pico, double taper) {

    public double de(Fase f) {
        return switch (f) {
            case BASE -> base;
            case PICO -> pico;
            case TAPER -> taper;
        };
    }
}
