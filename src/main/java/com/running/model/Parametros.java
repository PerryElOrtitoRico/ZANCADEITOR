package com.running.model;

import java.time.LocalDate;
import java.util.List;

/**
 * Datos de entrada para generar un plan. {@code inicio} es el lunes de la primera semana; el plan dura lo que suman
 * los bloques. {@code distancia} es el objetivo (fija el volumen).
 */
public record Parametros(Distancia distancia, int nivel, int dias, LocalDate inicio, List<BloquePrograma> bloques) {

    /** El domingo de la última semana. */
    public LocalDate fin() {
        return inicio.plusWeeks(bloques.stream().mapToInt(BloquePrograma::semanas).sum()).minusDays(1);
    }
}
