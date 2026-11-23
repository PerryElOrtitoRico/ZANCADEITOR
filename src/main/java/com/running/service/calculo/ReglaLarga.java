package com.running.service.calculo;

import com.running.model.Distancia;
import java.util.Map;

/**
 * La larga ocupa entre {@code minFraccion} y {@code maxFraccion} del volumen semanal, con topes por distancia en km o
 * minutos (sin entrada = sin tope). La última larga va al menos {@code diasMinimosAntesCarrera} días antes de la
 * carrera, contando desde el domingo de su semana.
 */
public record ReglaLarga(double minFraccion, double maxFraccion, Map<Distancia, Double> topeKm,
                         Map<Distancia, Double> topeMinutos, Map<Distancia, Integer> diasMinimosAntesCarrera) {}
