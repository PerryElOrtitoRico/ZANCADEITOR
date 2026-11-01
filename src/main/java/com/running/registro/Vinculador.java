package com.running.registro;

import java.util.Optional;

/** Propone a qué sesión del plan corresponde una actividad. */
public final class Vinculador {

    private Vinculador() {}

    /**
     * La sesión del plan de la fecha de la actividad que todavía no tiene otra salida vinculada. Sin sesión ese
     * día (descanso) o con la sesión ya ocupada por otra actividad (una borrada no ocupa), no propone nada. La carrera también se propone.
     */
    public static Optional<SesionPlan> proponer(ActividadTcx a, PlanArchivo plan, RegistroArchivo registro) {
        String idPropio = RegistroMutable.idDeActividad(a);
        for (SesionPlan sesion : plan.sesiones()) {
            if (!sesion.fecha().equals(a.fecha())) continue;
            boolean ocupada = registro.salidas().stream()
                    .anyMatch(s -> !s.estaBorrada() && sesion.id().equals(s.idPlan()) && !idPropio.equals(s.id()));
            if (!ocupada) return Optional.of(sesion);
        }
        return Optional.empty();
    }
}
