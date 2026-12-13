package com.running.service.calculo;

/**
 * Volumen escalonado: la primera semana arranca en {@code arranque} (fracción del volumen objetivo), sube parejo
 * durante {@code semanasSubida} semanas y la semana de descarga baja a {@code descarga}.
 */
public record ReglaEscalon(double arranque, double descarga, int semanasSubida) {}
