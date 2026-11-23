package com.running.registro;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.Optional;
import java.util.OptionalInt;

/** Propone a qué sesión del plan corresponde una actividad. */
public final class Vinculador {

    private Vinculador() {}

    /**
     * El día de la carrera, la carrera; si no, el primer día pendiente (de menor número, no ocupado por otra salida no
     * borrada) de la semana de la actividad. Fuera del plan o con la semana completa, nada.
     */
    public static Optional<SesionPlan> proponer(ActividadTcx a, PlanArchivo plan, RegistroArchivo registro) {
        String fecha = a.fecha();
        for (SesionPlan s : plan.sesiones()) {
            if (fecha.equals(s.fecha()) && !ocupada(s, a, registro)) return Optional.of(s);
        }
        OptionalInt semana = semanaDe(plan, LocalDate.parse(fecha));
        if (semana.isEmpty()) return Optional.empty();
        return plan.sesiones().stream()
                .filter(s -> s.semana() == semana.getAsInt() && s.fecha() == null && !ocupada(s, a, registro))
                .min(Comparator.comparingInt(SesionPlan::dia));
    }

    /** La semana del plan cuyo lunes ≤ fecha < lunes + 7. */
    public static OptionalInt semanaDe(PlanArchivo plan, LocalDate fecha) {
        for (SemanaArchivo s : plan.semanas()) {
            LocalDate lunes = LocalDate.parse(s.lunes());
            if (!fecha.isBefore(lunes) && fecha.isBefore(lunes.plusDays(7))) return OptionalInt.of(s.numero());
        }
        return OptionalInt.empty();
    }

    private static boolean ocupada(SesionPlan sesion, ActividadTcx a, RegistroArchivo registro) {
        String idPropio = RegistroMutable.idDeActividad(a);
        return registro.salidas().stream()
                .anyMatch(s -> !s.estaBorrada() && sesion.id().equals(s.idPlan()) && !idPropio.equals(s.id()));
    }
}
