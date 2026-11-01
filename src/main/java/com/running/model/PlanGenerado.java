package com.running.model;

import java.util.List;

/** Plan completo: las semanas con sus salidas y los avisos para el usuario. */
public record PlanGenerado(Parametros parametros, List<SemanaPlan> semanas, List<String> avisos) {}
