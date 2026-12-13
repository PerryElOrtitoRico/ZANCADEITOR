package com.running.service.analisis;

import com.running.registro.SalidaRegistro;
import com.running.service.calculo.Escalon.CuentaInicial;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

/** Cuántas semanas de subida lleva el corredor antes de un ciclo, según lo que realmente corrió. */
public final class HistoriaVolumen {

    private static final int SEMANAS_MIRADAS = 8;
    private static final double UMBRAL_DESCARGA = 0.85;

    private HistoriaVolumen() {}

    /**
     * Mira las 8 semanas (lunes a domingo) anteriores a {@code inicio}, de la más vieja a la más nueva. Una semana sin
     * km o con ≤ 85 % del máximo corrido hasta ahí es descarga y reinicia la cuenta; las demás suman una subida.
     * Devuelve la cuenta (tope {@code semanasSubida}) y los km de la semana inmediatamente anterior.
     */
    public static CuentaInicial cuenta(List<SalidaRegistro> salidas, LocalDate inicio, int semanasSubida) {
        LocalDate lunesInicio = inicio.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        int cuenta = 0;
        double maximo = 0;
        double km = 0;
        for (int i = SEMANAS_MIRADAS; i >= 1; i--) {
            LocalDate lunes = lunesInicio.minusWeeks(i);
            km = kmEntre(salidas, lunes, lunes.plusWeeks(1));
            if (km <= 0 || (maximo > 0 && km <= UMBRAL_DESCARGA * maximo)) {
                cuenta = 0;
                maximo = 0;
            } else {
                cuenta++;
                maximo = Math.max(maximo, km);
            }
        }
        return new CuentaInicial(Math.min(cuenta, semanasSubida), km);
    }

    private static double kmEntre(List<SalidaRegistro> salidas, LocalDate desde, LocalDate hastaExclusivo) {
        long metros = 0;
        for (SalidaRegistro s : salidas) {
            if (s.estaBorrada()) continue;
            LocalDate dia = LocalDate.parse(s.inicio().substring(0, 10));
            if (!dia.isBefore(desde) && dia.isBefore(hastaExclusivo)) metros += s.metros();
        }
        return metros / 1000.0;
    }
}
