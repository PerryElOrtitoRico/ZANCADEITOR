package com.running.service.calculo;

import com.running.model.Bloque;
import java.util.List;

/** Un nivel numerado (desde 1) de un tipo de salida, con sus bloques explícitos. */
public record NivelSalida(int nivel, List<Bloque> bloques) {}
