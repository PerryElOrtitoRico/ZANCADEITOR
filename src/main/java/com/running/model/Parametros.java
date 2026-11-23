package com.running.model;

import java.time.LocalDate;
import java.util.List;

/** Datos de entrada para generar un plan. {@code inicio} es el lunes de la primera semana. */
public record Parametros(Distancia distancia, LocalDate carrera, int nivel, int dias, LocalDate inicio,
                         List<BloquePrograma> bloques) {}
