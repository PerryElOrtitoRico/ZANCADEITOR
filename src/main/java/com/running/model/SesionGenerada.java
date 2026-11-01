package com.running.model;

import com.running.service.calculo.DiaPlan;

/** Una salida del plan en su día. {@code id} es {@code c<cicloId>-s<semana>-<fecha>}. */
public record SesionGenerada(String id, DiaPlan dia, Salida salida) {}
