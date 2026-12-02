package com.running.app.logica;

import com.running.registro.PlanArchivo;
import com.running.registro.RegistroArchivo;
import com.running.registro.SalidaRegistro;
import com.running.registro.SemanaArchivo;
import com.running.registro.SesionPlan;
import com.running.registro.Vinculador;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Lógica pura de las sesiones del plan en el celular. Nada modifica sus argumentos. */
public final class Sesiones {

    private Sesiones() {
    }

    /** Las sesiones de esa semana del plan, por número de día y con la carrera al final; vacía si no hay ninguna. */
    public static List<SesionPlan> deSemana(PlanArchivo plan, int semana) {
        List<SesionPlan> res = new ArrayList<>();
        for (SesionPlan s : plan.sesiones()) {
            if (s.semana() == semana) res.add(s);
        }
        res.sort(Comparator.comparing((SesionPlan s) -> s.fecha() != null).thenComparingInt(SesionPlan::dia));
        return res;
    }

    /**
     * La semana del plan que corresponde a esa fecha (la de su lunes); fuera del plan, la primera o la última. Un plan
     * sin semanas devuelve 1.
     */
    public static int semanaDe(PlanArchivo plan, LocalDate fecha) {
        if (plan.semanas().isEmpty()) return 1;
        java.util.OptionalInt semana = Vinculador.semanaDe(plan, fecha);
        if (semana.isPresent()) return semana.getAsInt();
        SemanaArchivo primera = plan.semanas().get(0);
        SemanaArchivo ultima = plan.semanas().get(plan.semanas().size() - 1);
        return fecha.isBefore(LocalDate.parse(primera.lunes())) ? primera.numero() : ultima.numero();
    }

    /**
     * La sesión con que abre la pantalla: el primer día pendiente (sin una salida no borrada); si están todos hechos, el
     * último. Null si la lista está vacía. {@code delaSemana} viene ordenada (ver {@link #deSemana}).
     */
    public static SesionPlan sesionInicial(List<SesionPlan> delaSemana, RegistroArchivo registro) {
        if (delaSemana.isEmpty()) return null;
        for (SesionPlan s : delaSemana) {
            if (!hecha(s, registro)) return s;
        }
        return delaSemana.get(delaSemana.size() - 1);
    }

    /** Si la sesión ya tiene una salida anotada (no borrada). */
    public static boolean hecha(SesionPlan sesion, RegistroArchivo registro) {
        for (SalidaRegistro x : registro.salidas()) {
            if (!x.estaBorrada() && sesion.id().equals(x.idPlan())) return true;
        }
        return false;
    }

    /** El lunes ISO de la primera semana del plan; "" si no tiene semanas. */
    public static String primeraFecha(PlanArchivo plan) {
        return plan.semanas().isEmpty() ? "" : plan.semanas().get(0).lunes();
    }

    private static LocalDate lunes(LocalDate f) {
        return f.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
}
