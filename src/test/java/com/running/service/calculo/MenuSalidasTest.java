package com.running.service.calculo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.running.model.Bloque;
import com.running.model.Salida;
import com.running.model.TipoSalida;
import org.junit.jupiter.api.Test;

class MenuSalidasTest {

    private final Tablas t = Tablas.originales();

    @Test
    void fundacion_40() {
        // Nivel 5 de Fundación: 5' Z1 + 30' Z2 + 5' Z1.
        Salida s = MenuSalidas.armar(TipoSalida.FUNDACION, 5, t, null);

        assertEquals(3, s.bloques().size());
        assertEquals(30.0, s.bloques().get(1).minutos());
        assertEquals(40, s.minutos(), 1e-9);
        assertEquals(40, s.minutosBaja(), 1e-9);
    }

    @Test
    void tempo_20() {
        // El brief habla de 20' de tempo: es el nivel 3 de la tabla (5' Z1 + 5' Z2 + 20' Z3 + 5' Z2 + 5' Z1).
        Salida s = MenuSalidas.armar(TipoSalida.TEMPO, 3, t, null);

        assertEquals(40, s.minutos(), 1e-9);
        assertEquals(20, s.minutosBaja(), 1e-9);
    }

    @Test
    void seriesCortas_6x1() {
        // Nivel 1: 5' Z1 + 5' Z2 + 6 x (1' Z5 / 2' Z1) + 5' Z1.
        Salida s = MenuSalidas.armar(TipoSalida.SERIES_CORTAS, 1, t, null);

        Bloque series = s.bloques().get(2);
        assertEquals(5, series.zona());
        assertEquals(6, series.repeticiones());
        assertEquals(15 + 18, s.minutos(), 1e-9);
        // Las series (con sus pausas) no aportan a la baja intensidad.
        assertEquals(15, s.minutosBaja(), 1e-9);
    }

    @Test
    void larga_sinRitmo() {
        Salida s = MenuSalidas.armar(TipoSalida.LARGA, 1, t, null);

        for (Bloque b : s.bloques()) {
            assertNotNull(b.minutos());
            assertNull(b.km());
        }
        // 9,6 km a 420 s/km de referencia = 67,2 minutos.
        assertEquals(9.6 * 420 / 60, s.minutos(), 1e-9);
        assertEquals(s.minutos(), s.minutosBaja(), 1e-9);
    }

    @Test
    void larga_conRitmo() {
        // El brief dice 10 km; la tabla no tiene ese nivel: se usa el nivel 1 (9,6 km) y se ajusta el esperado.
        Salida s = MenuSalidas.armar(TipoSalida.LARGA, 1, t, 400);

        for (Bloque b : s.bloques()) {
            assertNotNull(b.km());
            assertNull(b.minutos());
        }
        assertEquals(9.6 * 400 / 60, s.minutos(), 1e-9);
        assertEquals(64.0, s.minutos(), 1e-9);
    }

    @Test
    void nivelMasCercano_eligeElDeDuracionMasParecida() {
        assertEquals(5, MenuSalidas.nivelMasCercano(TipoSalida.FUNDACION, 41, t, null));
        assertEquals(1, MenuSalidas.nivelMasCercano(TipoSalida.FUNDACION, 1, t, null));
        assertEquals(9, MenuSalidas.nivelMasCercano(TipoSalida.FUNDACION, 500, t, null));
        // Empate entre 40 y 45: gana el menor.
        assertEquals(5, MenuSalidas.nivelMasCercano(TipoSalida.FUNDACION, 42.5, t, null));
    }
}
