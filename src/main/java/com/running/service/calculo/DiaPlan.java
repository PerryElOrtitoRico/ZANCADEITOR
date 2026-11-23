package com.running.service.calculo;

import java.time.LocalDate;

/** Un día de la semana: Día {@code numero} (0 en la carrera), su rol y la fecha (solo la carrera la tiene). */
public record DiaPlan(int numero, RolDia rol, LocalDate fecha) {}
