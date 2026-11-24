package com.running.service.calculo;

import static com.running.model.Fase.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.running.model.BloquePrograma;
import com.running.model.Distancia;
import com.running.model.Fase;
import com.running.model.Parametros;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProgramaTest {

    private static final LocalDate INICIO = LocalDate.of(2026, 11, 30);

    private static Parametros p(BloquePrograma... bloques) {
        return new Parametros(Distancia.K5, 3, 3, INICIO, List.of(bloques));
    }

    @Test
    void unSoloBloqueBaseDeUnaSemana() {
        ResultadoCiclo r = Programa.armar(p(new BloquePrograma(BASE, 1)));
        assertEquals(1, r.semanas().size());
        assertEquals(BASE, r.semanas().get(0).fase());
    }

    @Test
    void soloLasSemanasDeLosBloquesEnOrden() {
        Parametros par = p(new BloquePrograma(BASE, 3), new BloquePrograma(PICO, 2), new BloquePrograma(TAPER, 1));
        ResultadoCiclo r = Programa.armar(par);
        assertEquals(List.of(BASE, BASE, BASE, PICO, PICO, TAPER), r.semanas().stream().map(Semana::fase).toList());
        for (int i = 0; i < 6; i++) {
            assertEquals(INICIO.plusWeeks(i), r.semanas().get(i).lunes());
            assertEquals(i + 1, r.semanas().get(i).numero());
        }
        assertEquals(List.of(), r.avisos());
        assertEquals(LocalDate.of(2027, 1, 10), par.fin());
    }

    @Test
    void bloqueDeSeisSemanasFalla() {
        ParametrosInvalidosException e = assertThrows(ParametrosInvalidosException.class,
                () -> Programa.armar(p(new BloquePrograma(BASE, 6))));
        assertEquals("Cada bloque tiene de 1 a 5 semanas.", e.getMessage());
    }

    @Test
    void sinBloquesFalla() {
        assertThrows(ParametrosInvalidosException.class, () -> Programa.armar(p()));
    }

    @Test
    void inicioQueNoEsLunesFalla() {
        Parametros malo = new Parametros(Distancia.K5, 3, 3, INICIO.plusDays(1), List.of(new BloquePrograma(Fase.BASE, 2)));
        assertThrows(ParametrosInvalidosException.class, () -> Programa.armar(malo));
    }
}
