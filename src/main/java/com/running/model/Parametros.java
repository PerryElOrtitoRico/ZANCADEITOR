package com.running.model;

import java.time.LocalDate;

/** Datos de entrada para generar un plan. */
public record Parametros(Distancia distancia, LocalDate carrera, int nivel, int dias, int fcu, LocalDate hoy) {}
