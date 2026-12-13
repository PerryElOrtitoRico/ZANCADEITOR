package com.running.service.calculo;

import com.running.model.Distancia;
import java.util.Map;

/**
 * La larga ocupa entre {@code minFraccion} y {@code maxFraccion} del volumen semanal, con topes por distancia en km o
 * minutos (sin entrada = sin tope). Con 2 o 3 días de entrenamiento rige {@code topeMinutosPocosDias}.
 */
public record ReglaLarga(double minFraccion, double maxFraccion, Map<Distancia, Double> topeKm,
                         Map<Distancia, Double> topeMinutos,
                         Map<Distancia, Double> topeMinutosPocosDias) {}
