package com.running.registro;

import java.util.Optional;

/** Para qué tipo de salida se usa una zapatilla. */
public enum UsoZapatilla {
    BASE("Base"), INTERVALOS("Intervalos"), UMBRAL("Umbral"), TIRADAS_LARGAS("Tiradas largas"), CARRERA("Carrera");

    private final String texto;

    UsoZapatilla(String texto) {
        this.texto = texto;
    }

    public String texto() {
        return texto;
    }

    /** El uso que corresponde a un tipo de salida (por el nombre del {@code TipoSalida}); vacío si no hay. */
    public static Optional<UsoZapatilla> deTipo(String tipoSalida) {
        if (tipoSalida == null) return Optional.empty();
        return switch (tipoSalida) {
            case "RECUPERACION", "FUNDACION" -> Optional.of(BASE);
            case "SERIES_CORTAS", "SERIES_LARGAS" -> Optional.of(INTERVALOS);
            case "TEMPO", "FINAL_RAPIDO", "CRUCERO" -> Optional.of(UMBRAL);
            case "LARGA", "LARGA_FINAL_RAPIDO" -> Optional.of(TIRADAS_LARGAS);
            case "CARRERA" -> Optional.of(CARRERA);
            default -> Optional.empty();
        };
    }
}
