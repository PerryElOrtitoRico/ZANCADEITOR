package com.running.service.analisis;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.running.registro.SalidaRegistro;
import com.running.service.calculo.Escalon.CuentaInicial;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class HistoriaVolumenTest {

    private static final LocalDate INICIO = LocalDate.of(2026, 12, 14); // lunes

    /** Una salida por semana: kms[0] es la semana -N (la más vieja) y el último la -1. */
    private static List<SalidaRegistro> semanas(double... kms) {
        List<SalidaRegistro> l = new ArrayList<>();
        for (int i = 0; i < kms.length; i++) {
            if (kms[i] <= 0) continue;
            LocalDate dia = INICIO.minusWeeks(kms.length - i).plusDays(2);
            l.add(new SalidaRegistro("s" + i, null, dia + "T08:00:00", 1800, (int) Math.round(kms[i] * 1000), null,
                    null, null, null, null, "manual", null));
        }
        return l;
    }

    @Test
    void sinSalidasCuentaCero() {
        assertEquals(new CuentaInicial(0, 0), HistoriaVolumen.cuenta(List.of(), INICIO, 3));
    }

    @Test
    void tresSubidasSeguidas() {
        assertEquals(new CuentaInicial(3, 20), HistoriaVolumen.cuenta(semanas(18, 19, 20), INICIO, 3));
    }

    @Test
    void descargaPorUmbral() {
        assertEquals(new CuentaInicial(0, 16), HistoriaVolumen.cuenta(semanas(20, 20, 16), INICIO, 3));
        assertEquals(new CuentaInicial(3, 17.5), HistoriaVolumen.cuenta(semanas(20, 20, 17.5), INICIO, 3));
    }

    @Test
    void semanaVaciaReinicia() {
        assertEquals(new CuentaInicial(1, 18), HistoriaVolumen.cuenta(semanas(20, 0, 18), INICIO, 3));
    }

    @Test
    void topeEnSemanasSubida() {
        assertEquals(new CuentaInicial(2, 22), HistoriaVolumen.cuenta(semanas(18, 19, 20, 21, 22), INICIO, 2));
    }
}
