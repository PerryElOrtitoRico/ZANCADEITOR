package com.running.service.calculo;

import static com.running.model.PerfilVelocidad.SPEEDSTER;
import static com.running.model.TipoSalida.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.running.model.RangoRitmo;
import com.running.model.RitmosMcMillan;
import com.running.model.Salida;
import com.running.service.ritmos.RitmosPrueba;
import java.util.List;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class MenuSalidasTest {

    private final Tablas t = Tablas.originales();
    private final RitmosMcMillan r = RitmosPrueba.ejemplo();

    @Test
    void rodajeBase9() {
        Salida s = MenuSalidas.armar(FUNDACION, 9, t, r, SPEEDSTER);
        assertEquals(60, s.minutos(), 1e-9);
        assertEquals(8.514, s.km(), 0.005);
        assertEquals(60, s.minutosBaja(), 1e-9);
        assertEquals(List.of(new RangoRitmo(438, 471), new RangoRitmo(403, 431), new RangoRitmo(438, 471)), s.ritmos());
    }

    @Test
    void tiradaLarga1() {
        Salida s = MenuSalidas.armar(LARGA, 1, t, r, SPEEDSTER);
        assertEquals(9.6, s.km(), 1e-9);
        assertEquals((2.4 * 454.5 + 7.2 * 426.5) / 60, s.minutos(), 1e-9);
    }

    @Test
    void seriesCortasNoSumanBajaEnLasRepeticiones() {
        Salida s = MenuSalidas.armar(SERIES_CORTAS, 1, t, r, SPEEDSTER); // 5' Z1 · 5' Z2 · 6×(1' Z5 / 2' Z1) · 5' Z1
        assertEquals(33, s.minutos(), 1e-9);
        assertEquals(15, s.minutosBaja(), 1e-9);
    }

    @Test
    void nivelesPorKm() {
        assertEquals(OptionalInt.of(9), MenuSalidas.nivelHastaKm(FUNDACION, 8.75, t, r, SPEEDSTER));
        assertEquals(OptionalInt.of(8), MenuSalidas.nivelHastaKm(FUNDACION, 7.875, t, r, SPEEDSTER));
        assertEquals(OptionalInt.empty(), MenuSalidas.nivelHastaKm(LARGA, 8.75, t, r, SPEEDSTER));
        assertEquals(1, MenuSalidas.nivelMasCercanoKm(LARGA, 2, t, r, SPEEDSTER));
    }
}
