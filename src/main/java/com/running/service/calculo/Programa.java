package com.running.service.calculo;

import com.running.model.BloquePrograma;
import com.running.model.Parametros;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.List;

/** Arma las semanas de la programación a partir de los bloques elegidos por el usuario. */
public final class Programa {

    public static final int MIN_DIAS = 2;
    public static final int MAX_DIAS = 7;
    public static final int MAX_SEMANAS_BLOQUE = 5;

    private Programa() {}

    public static ResultadoCiclo armar(Parametros p) {
        if (p.dias() < MIN_DIAS || p.dias() > MAX_DIAS) {
            throw new ParametrosInvalidosException("Los días por semana deben estar entre 2 y 7.");
        }
        if (p.nivel() < 1 || p.nivel() > 3) throw new ParametrosInvalidosException("El nivel va de 1 a 3.");
        if (p.inicio().getDayOfWeek() != DayOfWeek.MONDAY) {
            throw new ParametrosInvalidosException("La programación empieza un lunes.");
        }
        if (p.bloques() == null || p.bloques().isEmpty()) {
            throw new ParametrosInvalidosException("Agregá al menos un bloque.");
        }
        for (BloquePrograma b : p.bloques()) {
            if (b.semanas() < 1 || b.semanas() > MAX_SEMANAS_BLOQUE) {
                throw new ParametrosInvalidosException("Cada bloque tiene de 1 a 5 semanas.");
            }
        }
        List<Semana> semanas = new ArrayList<>();
        int n = 0;
        for (BloquePrograma b : p.bloques()) {
            for (int i = 0; i < b.semanas(); i++) {
                n++;
                semanas.add(new Semana(n, p.inicio().plusWeeks(n - 1L), b.fase()));
            }
        }
        return new ResultadoCiclo(List.copyOf(semanas), List.of());
    }
}
