package com.running.registro;

import java.util.List;

/**
 * Contenido del archivo {@code running-plan} que va de la PC al celular. {@code zonasFc} son las zonas de frecuencia
 * cardíaca, solo como dato (vacía si el corredor no cargó su FCU).
 */
public record PlanArchivo(String formato, int version, long cicloId, String titulo, List<SemanaArchivo> semanas,
                          List<ZonaPlan> zonasFc, List<SesionPlan> sesiones) {
    public static final String FORMATO = "running-plan";
    public static final int VERSION = 2;
}
