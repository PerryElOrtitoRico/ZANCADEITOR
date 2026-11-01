package com.running.registro;

/**
 * Una salida hecha. {@code idPlan} es null si es extra; {@code origen} es {@code tcx} o {@code manual};
 * {@code idActividad} es el Id del TCX (null si es manual).
 */
public record SalidaRegistro(String id, String idPlan, String inicio, int segundos, int metros, Integer fcMedia,
                             Integer calorias, Integer pasos, Integer comoTermine, String nota, String origen,
                             String idActividad) {}
