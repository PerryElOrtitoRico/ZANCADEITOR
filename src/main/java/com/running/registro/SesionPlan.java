package com.running.registro;

import java.util.List;

/**
 * Sesión del archivo de plan: Día {@code dia} de la semana {@code semana} (0 en la carrera). {@code rol} es el nombre de
 * {@code RolDia}; {@code fecha} (ISO) solo la tiene la carrera; {@code tipo} es el nombre del tipo de salida.
 */
public record SesionPlan(String id, int semana, int dia, String rol, String fecha, String tipo, int nivel,
                         double minutos, double km, List<BloquePlan> bloques) {}
