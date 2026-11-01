package com.running.service.calculo;

/** Un nivel (1 a 3) de un plan: semanas por fase y carga semanal inicial y de pico, en minutos. */
public record NivelPlan(int base, int pico, int taper, int cargaInicial, int cargaPico) {}
