package com.running.registro;

/** Zona de frecuencia cardíaca del archivo de plan; fcMax y ritmoSegKm pueden ser null. */
public record ZonaPlan(int numero, String nombre, int fcMin, Integer fcMax, Integer ritmoSegKm) {}
