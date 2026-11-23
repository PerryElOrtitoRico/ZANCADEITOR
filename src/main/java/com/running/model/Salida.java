package com.running.model;

import java.util.List;

/**
 * Salida armada: tipo, nivel, bloques con el ritmo de cada uno y de su pausa (misma
 * posición; null sin pausa), duración y distancia estimadas.
 * {@code minutosBaja} es el tiempo suave (Z1 y Z2) que cuenta para el balance. La carrera no tiene bloques.
 */
public record Salida(TipoSalida tipo, int nivel, List<Bloque> bloques, List<RangoRitmo> ritmos,
                     List<RangoRitmo> ritmosPausa, double minutos,
                     double km, double minutosBaja) {}
