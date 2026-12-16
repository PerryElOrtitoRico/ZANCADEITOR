package com.running.registro;

import java.util.List;

/**
 * Contenido del archivo {@code running-plan} que va de la PC al celular. {@code zonasFc} son las zonas de frecuencia
 * cardíaca, solo como dato (vacía si el corredor no cargó su FCU). {@code calzado} son las zapatillas y
 * {@code salidasContadas} los ids de salidas que la PC ya sumó a los {@code kmBase}.
 */
public record PlanArchivo(String formato, int version, long cicloId, String titulo, List<SemanaArchivo> semanas,
                          List<ZonaPlan> zonasFc, List<SesionPlan> sesiones, List<ZapatillaPlan> calzado,
                          List<String> salidasContadas) {
    public static final String FORMATO = "running-plan";
    public static final int VERSION = 2;

    public PlanArchivo {
        calzado = calzado == null ? List.of() : calzado;
        salidasContadas = salidasContadas == null ? List.of() : salidasContadas;
    }

    /** Sin calzado. */
    public PlanArchivo(String formato, int version, long cicloId, String titulo, List<SemanaArchivo> semanas,
                       List<ZonaPlan> zonasFc, List<SesionPlan> sesiones) {
        this(formato, version, cicloId, titulo, semanas, zonasFc, sesiones, List.of(), List.of());
    }
}
