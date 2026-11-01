package com.running.model;

import com.running.service.calculo.Semana;
import java.util.List;

/**
 * Una semana del plan generado. {@code teoria} es la carga teórica en minutos; {@code planilla}, la suma real de
 * las salidas armadas (sin la carrera); {@code balanceBaja}, la fracción estimada de ese tiempo en Z1 y Z2
 * (0 si la semana no tiene minutos).
 */
public record SemanaPlan(Semana semana, int teoria, double planilla, double balanceBaja, List<SesionGenerada> sesiones) {}
