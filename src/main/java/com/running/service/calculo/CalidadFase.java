package com.running.service.calculo;

import com.running.model.Fase;
import com.running.model.TipoSalida;
import java.util.List;

/** Las salidas de calidad de una fase para un grupo de distancias, en el orden en que se alternan. */
public record CalidadFase(Fase fase, Tablas.GrupoDistancia grupo, List<TipoSalida> tipos) {}
