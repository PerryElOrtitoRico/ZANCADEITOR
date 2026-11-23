package com.running.registro;

import java.util.Locale;

/**
 * Cómo se llama cada tipo de salida al mostrarlo. Está en {@code registro} para que la PC y la app del celular
 * escriban exactamente lo mismo (con sus tildes): acá solo se conoce el nombre del tipo, no el modelo del cálculo.
 */
public final class NombresTipo {

    private NombresTipo() {}

    /**
     * El nombre de un tipo, a partir del nombre de su constante («LARGA_FINAL_RAPIDO» da «Tirada larga con final rápido», como en la hoja Tipos).
     * Un tipo que no se conoce se escribe en minúsculas, con espacios y la primera en mayúscula.
     */
    public static String de(String tipo) {
        if (tipo == null || tipo.isEmpty()) return "";
        return switch (tipo) {
            case "RECUPERACION" -> "Rodaje de recuperación";
            case "FUNDACION" -> "Rodaje base";
            case "LARGA" -> "Tirada larga";
            case "LARGA_FINAL_RAPIDO" -> "Tirada larga con final rápido";
            case "FINAL_RAPIDO" -> "Final rápido";
            case "TEMPO" -> "Tempo";
            case "CRUCERO" -> "Intervalos de crucero";
            case "SERIES_CORTAS" -> "Intervalos cortos";
            case "SERIES_LARGAS" -> "Intervalos largos";
            case "CARRERA" -> "Carrera";
            default -> {
                String t = tipo.replace('_', ' ').toLowerCase(Locale.ROOT);
                yield Character.toUpperCase(t.charAt(0)) + t.substring(1);
            }
        };
    }
}
