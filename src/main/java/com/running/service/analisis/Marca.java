package com.running.service.analisis;

/** Mejor marca en una distancia: la salida más rápida que cae dentro de ±10 % de esa distancia. */
public record Marca(double km, int ritmoSegKm, String fecha, String idSalida) {}
