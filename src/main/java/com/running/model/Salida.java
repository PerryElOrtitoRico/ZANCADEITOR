package com.running.model;

import java.util.List;

/**
 * Salida armada: tipo, nivel, bloques y duración total.
 * {@code minutosBaja} es el tiempo en baja intensidad (Z1 y Z2) que cuenta para el balance 80/20.
 */
public record Salida(TipoSalida tipo, int nivel, List<Bloque> bloques, double minutos, double minutosBaja) {}
