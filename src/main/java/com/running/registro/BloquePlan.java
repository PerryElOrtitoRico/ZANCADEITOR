package com.running.registro;

/** Tramo de una sesión del archivo de plan: se usa {@code minutos} o {@code km}, nunca los dos (el otro es null). */
public record BloquePlan(int zona, Double minutos, Double km, int repeticiones, Integer zonaPausa, Double minutosPausa) {}
