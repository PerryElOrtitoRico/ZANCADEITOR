package com.running.registro;

/**
 * Una salida hecha. {@code idPlan} es null si es extra; {@code origen} es {@code tcx} o {@code manual};
 * {@code idActividad} es el Id del TCX (null si es manual). {@code borrada} es opcional: {@code true} marca una salida
 * borrada en el celular (queda en el registro para que la PC también la elimine); null o false es una salida normal.
 * {@code detalle} es opcional: lo demás que traía el TCX (vueltas, desnivel, pausas…); null si es manual o no trae.
 * {@code idZapatilla} es la zapatilla usada (null si no se eligió ninguna).
 */
public record SalidaRegistro(String id, String idPlan, String inicio, int segundos, int metros, Integer fcMedia,
                             Integer calorias, Integer pasos, Integer comoTermine, String nota, String origen,
                             String idActividad, Boolean borrada, DetalleTcx detalle, String idZapatilla) {

    /** Sin zapatilla. */
    public SalidaRegistro(String id, String idPlan, String inicio, int segundos, int metros, Integer fcMedia,
                          Integer calorias, Integer pasos, Integer comoTermine, String nota, String origen,
                          String idActividad, Boolean borrada, DetalleTcx detalle) {
        this(id, idPlan, inicio, segundos, metros, fcMedia, calorias, pasos, comoTermine, nota, origen, idActividad,
                borrada, detalle, null);
    }

    /** Una salida normal (sin marca de borrada). */
    public SalidaRegistro(String id, String idPlan, String inicio, int segundos, int metros, Integer fcMedia,
                          Integer calorias, Integer pasos, Integer comoTermine, String nota, String origen,
                          String idActividad) {
        this(id, idPlan, inicio, segundos, metros, fcMedia, calorias, pasos, comoTermine, nota, origen, idActividad,
                null, null);
    }

    /** Sin detalle del TCX. */
    public SalidaRegistro(String id, String idPlan, String inicio, int segundos, int metros, Integer fcMedia,
                          Integer calorias, Integer pasos, Integer comoTermine, String nota, String origen,
                          String idActividad, Boolean borrada) {
        this(id, idPlan, inicio, segundos, metros, fcMedia, calorias, pasos, comoTermine, nota, origen, idActividad,
                borrada, null);
    }

    public boolean estaBorrada() {
        return Boolean.TRUE.equals(borrada);
    }
}
