package com.running.model;

import java.util.Map;

/**
 * Datos del corredor. {@code fcu} es la frecuencia cardíaca de umbral (0 si no la cargó; es solo un dato);
 * {@code ritmos} los de McMillan (null si todavía no los cargó); {@code perfil} el de velocidad;
 * {@code marcasManual} las marcas cargadas a mano (km a s/km).
 */
public record Corredor(int fcu, RitmosMcMillan ritmos, PerfilVelocidad perfil, Map<Double, Integer> marcasManual) {}
