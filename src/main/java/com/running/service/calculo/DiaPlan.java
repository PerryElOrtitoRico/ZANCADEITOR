package com.running.service.calculo;

import java.time.LocalDate;

/** Un día de entrenamiento de la semana: duro (calidad), largo (domingo) o la carrera misma. */
public record DiaPlan(LocalDate fecha, double minutos, boolean duro, boolean largo, boolean carrera) {}
