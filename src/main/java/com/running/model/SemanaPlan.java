package com.running.model;

import com.running.service.calculo.Semana;
import java.util.List;

/**
 * Una semana del plan generado. {@code teoriaKm} es el volumen de la regla; {@code planillaKm}, la suma real de las
 * salidas (sin la carrera); {@code balanceBaja}, la fracción estimada del tiempo en Z1 y Z2 (0 sin minutos).
 */
public record SemanaPlan(Semana semana, double teoriaKm, double planillaKm, double balanceBaja,
                         List<SesionGenerada> sesiones, TipoSemana tipo) {}
