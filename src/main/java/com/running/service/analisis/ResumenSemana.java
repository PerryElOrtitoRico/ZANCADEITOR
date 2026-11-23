package com.running.service.analisis;

/**
 * Lo planeado contra lo hecho en una semana. {@code planillaKm} y {@code hechoKm} no incluyen la carrera;
 * {@code minutosHechos} tampoco. {@code cumplimiento} es hecho / planilla en km (0 sin planilla);
 * {@code balanceEstimado} es la fracción estimada del tiempo suave de lo hecho y {@code evaluable} los minutos sobre los
 * que se calculó (solo las salidas vinculadas a una sesión con bloques): con 0 el balance no existe y se muestra «—».
 */
public record ResumenSemana(int semana, double planillaKm, double hechoKm, double minutosHechos, double cumplimiento,
                            double balanceEstimado, double evaluable) {}
