package com.running.service.analisis;

/**
 * Lo planeado contra lo hecho en una semana del ciclo. {@code planilla} y {@code hecho} son minutos (sin la carrera),
 * {@code kmHechos} incluye todas las salidas, {@code cumplimiento} es hecho / planilla (0 sin planilla) y
 * {@code balanceEstimado} es la fracción estimada del tiempo en baja intensidad (0 si no hay tiempo evaluable).
 */
public record ResumenSemana(int semana, double planilla, double hecho, double kmHechos, double cumplimiento,
                            double balanceEstimado) {}
