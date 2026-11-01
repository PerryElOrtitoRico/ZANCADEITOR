package com.running.registro;

import java.util.List;

/** Contenido del archivo {@code running-plan} que va de la PC al celular. */
public record PlanArchivo(String formato, int version, long cicloId, String titulo, List<ZonaPlan> zonas,
                          List<SesionPlan> sesiones) {
    public static final String FORMATO = "running-plan";
    public static final int VERSION = 1;
}
