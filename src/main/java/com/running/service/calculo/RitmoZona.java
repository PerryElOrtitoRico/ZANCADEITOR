package com.running.service.calculo;

import com.running.model.TipoSalida;

/**
 * Qué ritmo de McMillan corresponde a una zona de las estructuras. {@code tipo} null vale para todos los tipos; una
 * regla con tipo gana sobre la general. {@code clave} es una clave de {@code RitmosMcMillan}, {@code SPEED:400} (el
 * ritmo de 400 m del perfil) o {@code SPEED:1000+1200} (la unión de los rangos de 1000 y 1200 m).
 */
public record RitmoZona(int zona, TipoSalida tipo, String clave) {}
