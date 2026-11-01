package com.running.registro;

/** Resumen de una actividad leída de un TCX. {@code id} e {@code inicio} son el {@code Id} del archivo. */
public record ActividadTcx(String id, String inicio, int segundos, int metros, Integer fcMedia, Integer calorias,
                           Integer pasos) {

    /** Fecha AAAA-MM-DD: los 10 primeros caracteres de {@code inicio}. */
    public String fecha() {
        // Falta confirmar con Mi Fitness si la hora del Id es local o UTC real (Tarea 0).
        return inicio.substring(0, 10);
    }

    /** Ritmo medio en segundos por km, redondeado. */
    public int ritmoSegKm() {
        return (int) Math.round(segundos * 1000.0 / metros);
    }
}
