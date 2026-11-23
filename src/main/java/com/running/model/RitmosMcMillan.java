package com.running.model;

import java.time.LocalDate;
import java.util.Map;

/**
 * Ritmos de entrenamiento de la calculadora de McMillan. {@code entrenamiento} va por clave (las constantes de abajo);
 * {@code speed} y {@code sprint}, por perfil y distancia en metros. {@code origen} y {@code objetivo} son las marcas
 * tal como las muestra McMillan ({@code 5 km · 29:41}); {@code cargado}, el día en que se cargaron.
 */
public record RitmosMcMillan(Map<String, RangoRitmo> entrenamiento,
                             Map<PerfilVelocidad, Map<Integer, RangoRitmo>> speed,
                             Map<PerfilVelocidad, Map<Integer, RangoRitmo>> sprint,
                             String origen, String objetivo, LocalDate cargado) {

    public static final String RECOVERY = "RECOVERY";
    public static final String EASY = "EASY";
    public static final String LONG = "LONG";
    public static final String BAKKEN = "BAKKEN";
    public static final String STEADY = "STEADY";
    public static final String TEMPO = "TEMPO";
    public static final String TEMPO_INTERVALS = "TEMPO_INTERVALS";
    public static final String CRUISE = "CRUISE";
    public static final String THRESHOLD = "THRESHOLD";
    public static final String CV = "CV";
    public static final String VO2MAX = "VO2MAX";
    public static final String GOAL = "GOAL";
}
