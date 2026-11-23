package com.running.registro;

/**
 * Tramo de una sesión del archivo de plan: se usa {@code minutos} o {@code km}, nunca los dos (el otro es null). Lleva el
 * rango de ritmo del trabajo y, si hay pausa, el de la pausa (s/km).
 */
public record BloquePlan(int zona, Double minutos, Double km, int repeticiones, Integer zonaPausa, Double minutosPausa,
                         int ritmoMinSegKm, int ritmoMaxSegKm, Integer pausaRitmoMinSegKm, Integer pausaRitmoMaxSegKm) {}
