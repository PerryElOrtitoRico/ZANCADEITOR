package com.running.service.calculo;

import com.running.model.Fase;
import java.time.LocalDate;

/** Una semana de la programación (de lunes a domingo), numerada desde 1. */
public record Semana(int numero, LocalDate lunes, Fase fase) {}
