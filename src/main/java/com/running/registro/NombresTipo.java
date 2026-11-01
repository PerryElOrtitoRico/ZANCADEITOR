package com.running.registro;

import java.util.Locale;

/**
 * Cómo se llama cada tipo de salida al mostrarlo. Está en {@code registro} para que la PC y la app del celular
 * escriban exactamente lo mismo (con sus tildes): acá solo se conoce el nombre del tipo, no el modelo del cálculo.
 */
public final class NombresTipo {

    private NombresTipo() {}

    /**
     * El nombre de un tipo, a partir del nombre de su constante («LARGA_FINAL_RAPIDO» da «Larga con final rápido»).
     * Un tipo que no se conoce se escribe en minúsculas, con espacios y la primera en mayúscula.
     */
    public static String de(String tipo) {
        if (tipo == null || tipo.isEmpty()) return "";
        return switch (tipo) {
            case "RECUPERACION" -> "Recuperación";
            case "FUNDACION" -> "Fundación";
            case "LARGA" -> "Larga";
            case "FINAL_RAPIDO" -> "Final rápido";
            case "TEMPO" -> "Tempo";
            case "CRUCERO" -> "Crucero";
            case "LARGA_VELOCIDAD" -> "Larga con velocidad";
            case "LARGA_FINAL_RAPIDO" -> "Larga con final rápido";
            case "FARTLEK" -> "Fartlek";
            case "CUESTAS" -> "Cuestas";
            case "SERIES_CORTAS" -> "Series cortas";
            case "SERIES_LARGAS" -> "Series largas";
            case "SERIES_MIXTAS" -> "Series mixtas";
            case "CARRERA" -> "Carrera";
            default -> {
                String t = tipo.replace('_', ' ').toLowerCase(Locale.ROOT);
                yield Character.toUpperCase(t.charAt(0)) + t.substring(1);
            }
        };
    }
}
