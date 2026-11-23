package com.running.service.calculo;

import static com.running.model.Fase.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.model.BloquePrograma;
import com.running.model.Distancia;
import com.running.model.Fase;
import com.running.model.Parametros;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProgramaTest {

    private static final LocalDate INICIO = LocalDate.of(2026, 11, 30);

    private static Parametros p(LocalDate carrera, BloquePrograma... bloques) {
        return new Parametros(Distancia.K5, carrera, 3, 3, INICIO, List.of(bloques));
    }

    @Test
    void unSoloBloqueBaseDeUnaSemana() {
        ResultadoCiclo r = Programa.armar(p(LocalDate.of(2026, 12, 6), new BloquePrograma(BASE, 1)));
        assertEquals(1, r.semanas().size());
        assertEquals(BASE, r.semanas().get(0).fase());
        assertTrue(r.semanas().get(0).semanaCarrera());
    }

    @Test
    void bloquesEnOrden() {
        ResultadoCiclo r = Programa.armar(p(LocalDate.of(2027, 1, 10),
                new BloquePrograma(BASE, 3), new BloquePrograma(PICO, 2), new BloquePrograma(TAPER, 1)));
        assertEquals(List.of(BASE, BASE, BASE, PICO, PICO, TAPER), r.semanas().stream().map(Semana::fase).toList());
        for (int i = 0; i < 6; i++) {
            assertEquals(INICIO.plusWeeks(i), r.semanas().get(i).lunes());
            assertEquals(i + 1, r.semanas().get(i).numero());
        }
    }

    @Test
    void carreraEnLaUltimaSemana() {
        ResultadoCiclo r = Programa.armar(p(LocalDate.of(2027, 1, 10),
                new BloquePrograma(BASE, 3), new BloquePrograma(PICO, 2), new BloquePrograma(TAPER, 1)));
        assertTrue(r.semanas().get(5).semanaCarrera());
        assertFalse(r.semanas().get(4).semanaCarrera());
        assertEquals(List.of(), r.avisos());
    }

    @Test
    void carreraMiercolesEnBase() {
        ResultadoCiclo r = Programa.armar(p(LocalDate.of(2026, 12, 16), new BloquePrograma(BASE, 5)));
        assertEquals(3, r.semanas().size());
        assertTrue(r.semanas().get(2).semanaCarrera());
        assertEquals(BASE, r.semanas().get(2).fase());
        assertEquals(List.of("Las 2 semanas después de la carrera se cortaron."), r.avisos());
    }

    @Test
    void carreraDespuesDelFinal() {
        ResultadoCiclo r = Programa.armar(p(LocalDate.of(2027, 1, 26),
                new BloquePrograma(BASE, 4), new BloquePrograma(PICO, 1)));
        assertEquals(5, r.semanas().size());
        assertEquals(List.of("La programación termina el 03/01/2027 y la carrera es el 26/01/2027."), r.avisos());
    }

    @Test
    void carreraAntesDelInicioFalla() {
        assertThrows(ParametrosInvalidosException.class,
                () -> Programa.armar(p(LocalDate.of(2026, 11, 29), new BloquePrograma(BASE, 2))));
    }

    @Test
    void bloqueDeSeisSemanasFalla() {
        ParametrosInvalidosException e = assertThrows(ParametrosInvalidosException.class,
                () -> Programa.armar(p(LocalDate.of(2027, 1, 26), new BloquePrograma(BASE, 6))));
        assertEquals("Cada bloque tiene de 1 a 5 semanas.", e.getMessage());
    }

    @Test
    void sinBloquesFalla() {
        assertThrows(ParametrosInvalidosException.class, () -> Programa.armar(p(LocalDate.of(2027, 1, 26))));
    }

    @Test
    void inicioQueNoEsLunesFalla() {
        Parametros malo = new Parametros(Distancia.K5, LocalDate.of(2027, 1, 26), 3, 3, INICIO.plusDays(1),
                List.of(new BloquePrograma(Fase.BASE, 2)));
        assertThrows(ParametrosInvalidosException.class, () -> Programa.armar(malo));
    }
}
