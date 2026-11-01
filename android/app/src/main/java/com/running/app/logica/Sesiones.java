package com.running.app.logica;

import com.running.registro.PlanArchivo;
import com.running.registro.SesionPlan;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Lógica pura de las sesiones del plan en el celular. Nada modifica sus argumentos. */
public final class Sesiones {

    private Sesiones() {
    }

    /** Las sesiones de esa semana del plan, ordenadas por fecha; vacía si no hay ninguna. */
    public static List<SesionPlan> deSemana(PlanArchivo plan, int semana) {
        List<SesionPlan> res = new ArrayList<>();
        for (SesionPlan s : plan.sesiones()) {
            if (s.semana() == semana) res.add(s);
        }
        res.sort(Comparator.comparing(SesionPlan::fecha));
        return res;
    }

    /**
     * La semana del plan que corresponde a esa fecha. Si hay una sesión ese día, vale la semana que ella dice; si no, se
     * cuenta desde la primera sesión por semanas de lunes a domingo, sin salirse de la primera ni de la última semana del
     * plan. Un plan sin sesiones devuelve 1.
     */
    public static int semanaDe(PlanArchivo plan, LocalDate fecha) {
        if (plan.sesiones().isEmpty()) return 1;
        String iso = fecha.toString();
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        SesionPlan primera = plan.sesiones().get(0);
        for (SesionPlan s : plan.sesiones()) {
            if (s.fecha().equals(iso)) return s.semana();
            min = Math.min(min, s.semana());
            max = Math.max(max, s.semana());
            if (s.fecha().compareTo(primera.fecha()) < 0) primera = s;
        }
        LocalDate lunesBase = lunes(LocalDate.parse(primera.fecha()));
        long semanas = Math.floorDiv(ChronoUnit.DAYS.between(lunesBase, lunes(fecha)), 7L);
        long semana = primera.semana() + semanas;
        return (int) Math.max(min, Math.min(max, semana));
    }

    /**
     * La sesión con que abre la pantalla: la de {@code hoy} o la primera posterior; si ya pasaron todas, la última.
     * Null si la lista está vacía. {@code delaSemana} viene ordenada por fecha (ver {@link #deSemana}).
     */
    public static SesionPlan sesionInicial(List<SesionPlan> delaSemana, LocalDate hoy) {
        if (delaSemana.isEmpty()) return null;
        String iso = hoy.toString();
        for (SesionPlan s : delaSemana) {
            if (s.fecha().compareTo(iso) >= 0) return s;
        }
        return delaSemana.get(delaSemana.size() - 1);
    }

    /** La fecha ISO de la primera sesión del plan; "" si no tiene sesiones. */
    public static String primeraFecha(PlanArchivo plan) {
        String primera = "";
        for (SesionPlan s : plan.sesiones()) {
            if (primera.isEmpty() || s.fecha().compareTo(primera) < 0) primera = s.fecha();
        }
        return primera;
    }

    private static LocalDate lunes(LocalDate f) {
        return f.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
}
