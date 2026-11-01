package com.running.service.calculo;

import com.running.model.Fase;
import com.running.model.Parametros;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;

/** Calcula las semanas y las fases del ciclo de entrenamiento. */
public final class Ciclo {

    public static final int MAX_SEMANAS = 24;
    public static final int MIN_DIAS = 2;
    public static final int MAX_DIAS = 7;

    private Ciclo() {}

    public static ResultadoCiclo armar(Parametros p, Tablas t) {
        if (p.dias() < MIN_DIAS || p.dias() > MAX_DIAS) {
            throw new ParametrosInvalidosException("Los días por semana deben estar entre 2 y 7.");
        }
        if (p.carrera().isBefore(p.hoy())) {
            throw new ParametrosInvalidosException("La fecha de la carrera ya pasó.");
        }
        TablaPlan plan = t.planes().get(p.distancia());
        NivelPlan nivel = plan == null ? null : plan.niveles().get(p.nivel());
        if (nivel == null) {
            throw new ParametrosInvalidosException("No hay un plan de nivel " + p.nivel() + " para " + p.distancia() + ".");
        }

        LocalDate lunesHoy = lunes(p.hoy());
        LocalDate lunesCarrera = lunes(p.carrera());
        int disponibles = (int) (ChronoUnit.WEEKS.between(lunesHoy, lunesCarrera)) + 1;

        int pico = nivel.pico();
        int taper = nivel.taper();
        int base = nivel.base();
        int normal = base + pico + taper;
        List<String> avisos = new ArrayList<>();
        int largo = normal;

        if (disponibles < normal) {
            if (1 + pico + taper > disponibles) {
                throw new ParametrosInvalidosException("Faltan semanas: hay " + disponibles
                        + " y el plan necesita al menos " + (1 + pico + taper) + ".");
            }
            base = disponibles - pico - taper;
            largo = disponibles;
            avisos.add("Hay " + disponibles + " semanas en lugar de " + normal
                    + ": la base se recortó de " + nivel.base() + " a " + base + ".");
        } else if (disponibles > normal) {
            largo = Math.min(disponibles, Math.max(normal, MAX_SEMANAS));
            base += largo - normal;
        }

        // Si sobra tiempo, el ciclo arranca después de hoy y termina en la semana de la carrera.
        LocalDate inicio = lunesCarrera.minusWeeks(largo - 1L);
        int finBasePico = base + pico;
        List<Semana> semanas = new ArrayList<>();
        for (int n = 1; n <= largo; n++) {
            Fase fase = n <= base ? Fase.BASE : n <= finBasePico ? Fase.PICO : Fase.TAPER;
            // Recuperación en la 3, 6, 9... de base + pico, salvo la última antes del taper.
            boolean recuperacion = n <= finBasePico && n % 3 == 0 && n != finBasePico;
            semanas.add(new Semana(n, inicio.plusWeeks(n - 1L), fase, recuperacion));
        }
        return new ResultadoCiclo(List.copyOf(semanas), List.copyOf(avisos));
    }

    private static LocalDate lunes(LocalDate fecha) {
        return fecha.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
}
