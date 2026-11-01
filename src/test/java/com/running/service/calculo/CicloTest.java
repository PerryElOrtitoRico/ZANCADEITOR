package com.running.service.calculo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.model.Distancia;
import com.running.model.Fase;
import com.running.model.Parametros;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class CicloTest {

    private final Tablas t = Tablas.originales();
    // Lunes.
    private static final LocalDate HOY = LocalDate.of(2026, 11, 2);

    private static Parametros params(Distancia d, LocalDate carrera, int nivel, int dias) {
        return new Parametros(d, carrera, nivel, dias, 170, HOY);
    }

    /** Carrera un domingo, a {@code semanas} semanas contando la actual. */
    private static LocalDate carreraEn(int semanas) {
        return HOY.plusWeeks(semanas - 1).plusDays(6);
    }

    private static long contar(List<Semana> semanas, Fase f) {
        return semanas.stream().filter(s -> s.fase() == f).count();
    }

    @Test
    void largoNormal_10K() {
        ResultadoCiclo r = Ciclo.armar(params(Distancia.K10, carreraEn(12), 1, 5), t);

        assertEquals(12, r.semanas().size());
        assertEquals(6, contar(r.semanas(), Fase.BASE));
        assertEquals(4, contar(r.semanas(), Fase.PICO));
        assertEquals(2, contar(r.semanas(), Fase.TAPER));
        assertTrue(r.avisos().isEmpty());
        assertEquals(1, r.semanas().get(0).numero());
        assertEquals(HOY, r.semanas().get(0).lunes());
        assertEquals(DayOfWeek.MONDAY, r.semanas().get(11).lunes().getDayOfWeek());
        // Recuperación en las semanas 3, 6 y 9.
        for (Semana s : r.semanas()) {
            assertEquals(s.numero() == 3 || s.numero() == 6 || s.numero() == 9, s.recuperacion(), "semana " + s.numero());
        }
    }

    @Test
    void recorta_media() {
        ResultadoCiclo r = Ciclo.armar(params(Distancia.MEDIA, carreraEn(10), 2, 5), t);

        assertEquals(10, r.semanas().size());
        assertEquals(1, contar(r.semanas(), Fase.BASE));
        assertEquals(7, contar(r.semanas(), Fase.PICO));
        assertEquals(2, contar(r.semanas(), Fase.TAPER));
        assertEquals(1, r.avisos().size());
    }

    @Test
    void extiende_maratonHasta24() {
        ResultadoCiclo r = Ciclo.armar(params(Distancia.MARATON, carreraEn(30), 1, 5), t);

        assertEquals(24, r.semanas().size());
        assertEquals(15, contar(r.semanas(), Fase.BASE));
        assertEquals(HOY.plusWeeks(6), r.semanas().get(0).lunes());
        assertEquals(carreraEn(30).minusDays(6), r.semanas().get(23).lunes());
    }

    @Test
    void extiende_sinPasarseDelTiempoDisponible() {
        // 14 semanas para un 10K de 12: la base se alarga 2 semanas y el ciclo empieza hoy.
        ResultadoCiclo r = Ciclo.armar(params(Distancia.K10, carreraEn(14), 1, 5), t);

        assertEquals(14, r.semanas().size());
        assertEquals(8, contar(r.semanas(), Fase.BASE));
        assertEquals(HOY, r.semanas().get(0).lunes());
    }

    @Test
    void tiempoInsuficiente() {
        ParametrosInvalidosException e = assertThrows(ParametrosInvalidosException.class,
                () -> Ciclo.armar(params(Distancia.K5, carreraEn(5), 1, 5), t));

        assertTrue(e.getMessage().contains("semanas"));
    }

    @Test
    void fechaPasada() {
        ParametrosInvalidosException e = assertThrows(ParametrosInvalidosException.class,
                () -> Ciclo.armar(params(Distancia.K10, HOY.minusDays(1), 1, 5), t));

        assertTrue(e.getMessage().contains("fecha"));
    }

    @Test
    void diasFueraDeRango() {
        assertThrows(ParametrosInvalidosException.class,
                () -> Ciclo.armar(params(Distancia.K10, carreraEn(12), 1, 1), t));
        assertThrows(ParametrosInvalidosException.class,
                () -> Ciclo.armar(params(Distancia.K10, carreraEn(12), 1, 8), t));
    }

    @Test
    void ultimaAntesDelTaper_noEsRecuperacion() {
        // 10K con 14 semanas: base 8 + pico 4 = 12, y la semana 12 sería múltiplo de 3.
        ResultadoCiclo r = Ciclo.armar(params(Distancia.K10, carreraEn(14), 1, 5), t);

        Semana ultima = r.semanas().get(11);
        assertEquals(Fase.PICO, ultima.fase());
        assertFalse(ultima.recuperacion());
        assertTrue(r.semanas().get(8).recuperacion());
        for (Semana s : r.semanas()) {
            if (s.fase() == Fase.TAPER) assertFalse(s.recuperacion());
        }
    }
}
