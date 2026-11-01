package com.running.service.calculo;

import java.util.Map;

/** Los niveles de un plan de una distancia, por número de nivel (1 a 3). */
public record TablaPlan(Map<Integer, NivelPlan> niveles) {}
