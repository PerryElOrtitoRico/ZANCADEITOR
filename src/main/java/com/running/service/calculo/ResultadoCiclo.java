package com.running.service.calculo;

import java.util.List;

/** Semanas del ciclo y avisos para el usuario (por ejemplo, que se recortó la base). */
public record ResultadoCiclo(List<Semana> semanas, List<String> avisos) {}
