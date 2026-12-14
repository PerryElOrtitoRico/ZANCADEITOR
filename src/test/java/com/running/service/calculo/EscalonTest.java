package com.running.service.calculo;

import static com.running.model.TipoSemana.DESCARGA;
import static com.running.model.TipoSemana.SUBIDA;
import static com.running.model.TipoSemana.TAPER;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.running.model.Fase;
import com.running.model.TipoSemana;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class EscalonTest {

    private static final ReglaEscalon REGLA = new ReglaEscalon(0.85, 0.8, 3);

    private static List<Semana> semanas(Object... tramos) {
        List<Semana> l = new ArrayList<>();
        for (int t = 0; t < tramos.length; t += 2) {
            for (int i = 0; i < (int) tramos[t + 1]; i++) {
                l.add(new Semana(l.size() + 1, LocalDate.of(2027, 1, 4).plusWeeks(l.size()), (Fase) tramos[t]));
            }
        }
        return l;
    }

    private static double[] vol(List<Semana> s, List<TipoSemana> t, double anterior) {
        return Escalon.volumenes(s, t, f -> f == Fase.TAPER ? 10 : 20, REGLA, anterior);
    }

    @Test
    void rampaDeCuatro() {
        var s = semanas(Fase.BASE, 4);
        var t = Escalon.tipos(s, 3, 0);
        assertEquals(List.of(SUBIDA, SUBIDA, SUBIDA, DESCARGA), t);
        assertArrayEquals(new double[] {17, 18.5, 20, 16}, vol(s, t, 0), 0.01);
    }

    @Test
    void rampaDeCincoYDeNueve() {
        var s5 = semanas(Fase.BASE, 5);
        assertArrayEquals(new double[] {17, 18, 19, 15.2, 20}, vol(s5, Escalon.tipos(s5, 3, 0), 0), 0.01);
        var s9 = semanas(Fase.BASE, 9);
        assertArrayEquals(new double[] {17, 17.5, 18, 14.4, 18.5, 19, 19.5, 15.6, 20},
                vol(s9, Escalon.tipos(s9, 3, 0), 0), 0.01);
    }

    @Test
    void dosSubidasTopanDiezPorCiento() {
        var s = semanas(Fase.BASE, 2);
        assertArrayEquals(new double[] {17, 18.7}, vol(s, Escalon.tipos(s, 3, 0), 0), 0.01);
    }

    @Test
    void unaSubidaVaAlTecho() {
        var s = semanas(Fase.BASE, 1);
        assertArrayEquals(new double[] {20}, vol(s, Escalon.tipos(s, 3, 0), 0), 0.01);
    }

    @Test
    void picoNoSaltaMasDeDiezPorCientoAlCambiarDeFase() {
        // Media nivel 1: techo BASE 31,6 km y PICO 42,2 km; el PICO sube de a 10 % desde la última subida de la BASE
        var s = semanas(Fase.BASE, 5, Fase.PICO, 5);
        var t = Escalon.tipos(s, 3, 0);
        assertEquals(List.of(SUBIDA, SUBIDA, SUBIDA, DESCARGA, SUBIDA, SUBIDA, SUBIDA, DESCARGA, SUBIDA, SUBIDA), t);
        double km = 21.0975;
        double[] v = Escalon.volumenes(s, t, f -> f == Fase.BASE ? 1.5 * km : 2 * km, REGLA, 0);
        assertArrayEquals(new double[] {26.899, 28.481, 30.064, 24.051, 31.646, 34.811, 38.292, 30.634, 42.121, 42.195},
                v, 0.01);
    }

    @Test
    void picoBajoElDeLaBaseNoCambia() {
        // 5K: el techo del PICO queda debajo del de la BASE y va directo a su techo
        var s = semanas(Fase.BASE, 1, Fase.PICO, 2);
        double[] v = Escalon.volumenes(s, Escalon.tipos(s, 3, 0), f -> f == Fase.BASE ? 20 : 17.5, REGLA, 0);
        assertArrayEquals(new double[] {20, 17.5, 17.5}, v, 0.01);
    }

    @Test
    void planQueEmpiezaEnPicoArrancaDeLoAnterior() {
        var s = semanas(Fase.PICO, 3);
        var t = Escalon.tipos(s, 3, 0);
        // Con historia: 10 % sobre la semana anterior; sin historia arranca al 85 % del techo, como la BASE
        assertArrayEquals(new double[] {16.5, 18.15, 19.965}, vol(s, t, 15), 0.01);
        assertArrayEquals(new double[] {17, 18.7, 20}, vol(s, t, 0), 0.01);
    }

    @Test
    void cuentaCruzaFases() {
        var t = Escalon.tipos(semanas(Fase.BASE, 5, Fase.BASE, 4), 3, 0);
        for (int i = 0; i + 3 < t.size(); i++) {
            assertNotEquals(List.of(SUBIDA, SUBIDA, SUBIDA, SUBIDA), t.subList(i, i + 4));
        }
        assertEquals(List.of(SUBIDA, SUBIDA, SUBIDA, DESCARGA, SUBIDA, SUBIDA),
                Escalon.tipos(semanas(Fase.BASE, 3, Fase.PICO, 3), 3, 0));
    }

    @Test
    void taperCuentaComoDescarga() {
        var t = Escalon.tipos(semanas(Fase.PICO, 2, Fase.TAPER, 1, Fase.PICO, 2), 3, 2);
        assertEquals(List.of(SUBIDA, DESCARGA, TAPER, SUBIDA, SUBIDA), t);
    }

    @Test
    void descargaEnLaSemanaUno() {
        var s = semanas(Fase.BASE, 2);
        var t = Escalon.tipos(s, 3, 3);
        assertEquals(DESCARGA, t.get(0));
        assertEquals(15.2, vol(s, t, 19)[0], 0.01);
    }

    @Test
    void correrRepiteYDesplaza() {
        var s = semanas(Fase.BASE, 4);
        var t = Escalon.tipos(s, 3, 0);
        assertArrayEquals(new double[] {17, 17, 18.5, 14.8},
                Escalon.correr(s, t, new double[] {17, 18.5, 20, 16}, 1), 0.01);
    }

    @Test
    void correrNoTocaOtraFase() {
        // La descarga del tramo baja en proporción a su semana anterior; las del PICO quedan como estaban
        var s = semanas(Fase.BASE, 5, Fase.PICO, 4);
        var t = Escalon.tipos(s, 3, 0);
        assertEquals(List.of(SUBIDA, SUBIDA, SUBIDA, DESCARGA, SUBIDA, SUBIDA, SUBIDA, DESCARGA, SUBIDA), t);
        assertArrayEquals(new double[] {17, 17, 18, 15 * 18 / 19.0, 19, 20, 20, 15, 20},
                Escalon.correr(s, t, new double[] {17, 18, 19, 15, 20, 20, 20, 15, 20}, 1), 0.01);
    }

    @Test
    void correrSobreDescargaNoCambia() {
        var s = semanas(Fase.BASE, 4);
        var t = Escalon.tipos(s, 3, 0);
        assertArrayEquals(new double[] {17, 18.5, 20, 16},
                Escalon.correr(s, t, new double[] {17, 18.5, 20, 16}, 3), 0.01);
    }
}
