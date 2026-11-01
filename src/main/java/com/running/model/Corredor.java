package com.running.model;

import java.util.Map;

/**
 * Datos del corredor. {@code fcu} es la frecuencia cardíaca de umbral (0 si todavía no la cargó);
 * {@code ritmosSegKm} el ritmo de cada zona (número de zona a s/km, solo las zonas con ritmo asignado);
 * {@code marcasManual} las marcas cargadas a mano (km a s/km), que se suman a las que salen de las salidas hechas.
 */
public record Corredor(int fcu, Map<Integer, Integer> ritmosSegKm, Map<Double, Integer> marcasManual) {}
