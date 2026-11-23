package com.running.service.calculo;

import com.running.model.BloquePrograma;
import com.running.model.Parametros;
import java.time.DayOfWeek;
import java.time.LocalDate;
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
        if (p.carrera().isBefore(p.inicio())) {
            throw new ParametrosInvalidosException("La carrera es antes del inicio de la programación.");
        }

        List<Semana> semanas = new ArrayList<>();
        List<String> avisos = new ArrayList<>();
        int total = p.bloques().stream().mapToInt(BloquePrograma::semanas).sum();
        int n = 0;
        for (BloquePrograma b : p.bloques()) {
            for (int i = 0; i < b.semanas(); i++) {
                n++;
                LocalDate lunes = p.inicio().plusWeeks(n - 1L);
                boolean carrera = !p.carrera().isBefore(lunes) && !p.carrera().isAfter(lunes.plusDays(6));
                semanas.add(new Semana(n, lunes, b.fase(), carrera));
                if (carrera) {
                    int cortadas = total - n;
                    if (cortadas > 0) {
                        avisos.add(cortadas == 1 ? "La semana después de la carrera se cortó."
                                : "Las " + cortadas + " semanas después de la carrera se cortaron.");
                    }
                    return new ResultadoCiclo(List.copyOf(semanas), List.copyOf(avisos));
                }
            }
        }
        LocalDate fin = p.inicio().plusWeeks(total).minusDays(1);
        avisos.add("La programación termina el " + EntradaPlan.formatearFecha(fin) + " y la carrera es el "
                + EntradaPlan.formatearFecha(p.carrera()) + ".");
        return new ResultadoCiclo(List.copyOf(semanas), List.copyOf(avisos));
    }
}
