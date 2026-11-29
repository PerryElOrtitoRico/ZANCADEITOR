package com.running.registro;

/** Resumen de una actividad leída de un TCX. {@code id} es el {@code Id} del archivo (en UTC); {@code inicio}, esa hora en la zona local;
 * {@code detalle} es lo demás que trae el archivo (null si no trae nada). */
public record ActividadTcx(String id, String inicio, int segundos, int metros, Integer fcMedia, Integer calorias,
                           Integer pasos, DetalleTcx detalle) {

    /** Sin detalle (solo el resumen). */
    public ActividadTcx(String id, String inicio, int segundos, int metros, Integer fcMedia, Integer calorias,
                        Integer pasos) {
        this(id, inicio, segundos, metros, fcMedia, calorias, pasos, null);
    }

    /** Fecha AAAA-MM-DD: los 10 primeros caracteres de {@code inicio}. */
    public String fecha() {
        return inicio.substring(0, 10);
    }

    /** Ritmo medio en segundos por km, redondeado. */
    public int ritmoSegKm() {
        return (int) Math.round(segundos * 1000.0 / metros);
    }
}
