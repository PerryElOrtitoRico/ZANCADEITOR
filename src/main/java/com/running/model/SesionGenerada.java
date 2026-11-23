package com.running.model;

import com.running.service.calculo.DiaPlan;

/** Una salida del plan en su día. {@code id} es {@code c<ciclo>-s<semana>-d<día>} o {@code c<ciclo>-s<semana>-carrera}. */
public record SesionGenerada(String id, DiaPlan dia, Salida salida) {}
