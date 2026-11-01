package com.running.service.calculo;

import com.running.model.Distancia;
import com.running.model.Fase;
import com.running.model.TipoSalida;

/** Tipo de salida de calidad del martes y del viernes para una fase y una distancia. */
public record ReglaCalidad(Fase fase, Distancia distancia, TipoSalida martes, TipoSalida viernes) {}
