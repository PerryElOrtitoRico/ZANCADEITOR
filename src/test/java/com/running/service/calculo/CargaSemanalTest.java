package com.running.service.calculo;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.running.model.Distancia;
import com.running.model.Parametros;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class CargaSemanalTest {

    private final Tablas t = Tablas.originales();
    private static final LocalDate HOY = LocalDate.of(2026, 11, 2);

    private int[] carga(Distancia d, int semanas, int nivel, int dias) {
        Parametros p = new Parametros(d, HOY.plusWeeks(semanas - 1).plusDays(6), nivel, dias, 170, HOY);
        return CargaSemanal.teoria(p, Ciclo.armar(p, t).semanas(), t);
    }

    @Test
    void k5_nivel1_7dias() {
        assertArrayEquals(new int[] {130, 145, 127, 174, 188, 162, 217, 232, 139}, carga(Distancia.K5, 9, 1, 7));
    }

    @Test
    void k10_taperDoble() {
        int[] c = carga(Distancia.K10, 12, 1, 7);

        assertEquals(12, c.length);
        assertEquals(Math.round(236 * 0.75), c[10]);
        assertEquals(Math.round(236 * 0.5), c[11]);
    }

    @Test
    void factorDias_2() {
        int[] siete = carga(Distancia.K10, 12, 1, 7);
        int[] dos = carga(Distancia.K10, 12, 1, 2);

        for (int i = 0; i < siete.length; i++) {
            assertEquals(siete[i] * 0.4, dos[i], 1.0, "semana " + (i + 1));
        }
    }
}
