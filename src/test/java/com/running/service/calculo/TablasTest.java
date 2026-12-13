package com.running.service.calculo;

import static com.running.model.TipoSalida.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.running.model.Bloque;
import com.running.model.Distancia;
import com.running.model.Fase;
import com.running.model.TipoSalida;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TablasTest {

    private final Tablas t = Tablas.originales();

    @Test
    void menuTieneLosNueveTiposDeLaHoja() {
        Map<TipoSalida, Integer> conteos = new EnumMap<>(TipoSalida.class);
        t.menu().forEach((k, v) -> conteos.put(k, v.size()));
        assertEquals(Map.of(RECUPERACION, 9, FUNDACION, 12, LARGA, 15, LARGA_FINAL_RAPIDO, 6, FINAL_RAPIDO, 10,
                TEMPO, 10, CRUCERO, 5, SERIES_CORTAS, 8, SERIES_LARGAS, 10), conteos);
    }

    @Test
    void intervalosCortos3() {
        assertEquals(List.of(new Bloque(1, 5.0, null, 1, null, null), new Bloque(2, 5.0, null, 1, null, null),
                        new Bloque(5, 1.5, null, 6, 1, 2.5), new Bloque(1, 5.0, null, 1, null, null)),
                t.menu().get(SERIES_CORTAS).get(2).bloques());
    }

    @Test
    void tiradaLarga1() {
        assertEquals(List.of(new Bloque(1, null, 1.6, 1, null, null), new Bloque(2, null, 7.2, 1, null, null),
                new Bloque(1, null, 0.8, 1, null, null)), t.menu().get(LARGA).get(0).bloques());
    }

    @Test
    void multiplicadores() {
        assertEquals(2.0, t.multiplicadores().get(Distancia.MARATON).get(3).pico());
        assertEquals(4.0, t.multiplicadores().get(Distancia.K10).get(1).de(Fase.BASE));
        assertEquals(1.0, t.multiplicadores().get(Distancia.MEDIA).get(1).de(Fase.TAPER));
    }

    @Test
    void originalesTraenEscalonYTopes() {
        assertEquals(new ReglaEscalon(0.85, 0.80, 3), t.escalon());
        assertEquals(Map.of(Distancia.K5, 75.0, Distancia.K10, 90.0, Distancia.MEDIA, 135.0),
                t.larga().topeMinutosPocosDias());
        List<NivelSalida> fundacion = t.menu().get(FUNDACION);
        assertEquals(12, fundacion.get(fundacion.size() - 1).nivel());
        assertEquals(75.0, fundacion.get(11).bloques().stream().mapToDouble(Bloque::minutos).sum());
    }

    @Test
    void reglaDeLargaYCalidad() {
        assertEquals(0.35, t.larga().maxFraccion());
        assertEquals(32.0, t.larga().topeKm().get(Distancia.MARATON));
        assertEquals(List.of(SERIES_LARGAS, SERIES_CORTAS, TEMPO), t.calidad(Fase.PICO, Distancia.K5));
        assertEquals(List.of(TEMPO, CRUCERO), t.calidad(Fase.PICO, Distancia.MARATON));
        assertEquals(new Rango(0.83, 0.87), t.balance().get(Fase.BASE));
    }
}
