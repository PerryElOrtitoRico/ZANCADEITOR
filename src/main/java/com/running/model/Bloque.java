package com.running.model;

/**
 * Tramo de una salida: una zona durante cierto tiempo o distancia, repetido {@code repeticiones} veces.
 * Si hay pausa, se hace después de cada repetición (también de la última), en {@code zonaPausa}.
 * Se usa {@code minutos} o {@code km}, nunca los dos (el otro es null).
 */
public record Bloque(int zona, Double minutos, Double km, int repeticiones, Integer zonaPausa, Double minutosPausa) {}
