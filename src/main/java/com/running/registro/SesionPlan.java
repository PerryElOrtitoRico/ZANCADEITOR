package com.running.registro;

import java.util.List;

/** Sesión del archivo de plan. {@code fecha} es ISO (AAAA-MM-DD) y {@code tipo} el nombre del tipo de salida. */
public record SesionPlan(String id, String fecha, String tipo, int semana, String fase, double minutos,
                         List<BloquePlan> bloques) {}
