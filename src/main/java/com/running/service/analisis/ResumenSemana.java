package com.running.service.analisis;

/**
 * Lo planeado contra lo hecho en una semana del ciclo. {@code planilla} y {@code hecho} son minutos (sin la carrera),
 * {@code kmHechos} incluye todas las salidas, {@code cumplimiento} es hecho / planilla (0 sin planilla),
 * {@code balanceEstimado} es la fracción estimada del tiempo en baja intensidad y {@code evaluable} los minutos sobre
 * los que se calculó (las salidas sin FC ni bloques no cuentan): con 0 el balance no existe y se muestra «—».
 */
public record ResumenSemana(int semana, double planilla, double hecho, double kmHechos, double cumplimiento,
                            double balanceEstimado, double evaluable) {}
