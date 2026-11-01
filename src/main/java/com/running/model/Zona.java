package com.running.model;

/** Zona de frecuencia cardíaca. fcMax y ritmoSegKm pueden ser null (sin tope / sin ritmo asignado). */
public record Zona(int numero, String nombre, int fcMin, Integer fcMax, Integer ritmoSegKm) {}
