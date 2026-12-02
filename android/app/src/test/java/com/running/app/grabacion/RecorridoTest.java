package com.running.app.grabacion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.registro.ActividadTcx;
import com.running.registro.LectorTcx;
import java.util.List;
import org.junit.jupiter.api.Test;

class RecorridoTest {

    static final long T0 = 1_764_700_000_000L;
    /** Grados de latitud por metro (aprox.). */
    static final double GRADO_POR_METRO = 1 / 111_195.0;

    /** Punto a {@code metros} al norte del origen, a los {@code seg} segundos. */
    static PuntoGps punto(double seg, double metros, Integer fc) {
        return new PuntoGps(T0 + Math.round(seg * 1000), -34.6 + metros * GRADO_POR_METRO, -58.4, 25.0, 5, fc);
    }

    /** Corre a 3 m/s (5:33 /km), un punto por segundo, hasta {@code metros}. */
    static Recorrido correr(int segundos) {
        Recorrido r = new Recorrido();
        for (int s = 0; s <= segundos; s++) r.agregar(punto(s, s * 3.0, 150 + s % 10));
        return r;
    }

    @Test
    void vueltasDeUnKm() {
        Recorrido r = correr(1010); // 3030 m
        assertEquals(3030, r.metros(), 2);
        assertEquals(1010, r.segundos(), 1e-9);
        List<Recorrido.Vuelta> v = r.vueltas();
        assertEquals(3, r.vueltasCerradas());
        assertEquals(4, v.size()); // más los últimos 30 m
        assertEquals(1000, v.get(0).metros(), 3);
        assertEquals(333, v.get(0).segundos(), 1.5);
        assertEquals(333, r.ritmoMedio(), 1);
        assertEquals(333, r.ritmoActual(), 1);
        assertNotNull(v.get(0).fcMedia());
    }

    @Test
    void ultimaVueltaIncompleta() {
        List<Recorrido.Vuelta> v = correr(500).vueltas(); // 1500 m
        assertEquals(2, v.size());
        assertEquals(500, v.get(1).metros(), 3);
    }

    @Test
    void puntosImprecisosYSaltosSeDescartan() {
        Recorrido r = new Recorrido();
        assertTrue(r.agregar(punto(0, 0, null)));
        assertFalse(r.agregar(new PuntoGps(T0 + 1000, -34.6 + 3 * GRADO_POR_METRO, -58.4, null, 50, null)));
        assertFalse(r.agregar(punto(2, 500, null))); // 250 m/s
        assertFalse(r.agregar(punto(0, 3, null))); // misma hora que el anterior aceptado
        assertTrue(r.agregar(punto(2, 6, null)));
        assertEquals(6, r.metros(), 0.1);
        assertEquals(2, r.segundos(), 1e-9);
    }

    @Test
    void laPausaNoSumaTiempoNiDistancia() {
        Recorrido r = new Recorrido();
        for (int s = 0; s <= 100; s++) r.agregar(punto(s, s * 3.0, null));
        r.pausar();
        assertFalse(r.agregar(punto(150, 400, null)));
        assertEquals(100, r.segundos(T0 + 200_000), 1e-9);
        r.seguir();
        // Al seguir, el primer punto solo marca desde dónde (caminó 200 m en la pausa)
        assertTrue(r.agregar(punto(200, 500, null)));
        assertTrue(r.agregar(punto(201, 503, null)));
        assertEquals(303, r.metros(), 0.5);
        assertEquals(101, r.segundos(), 1e-9);
        assertEquals(101.5, r.segundos(T0 + 201_500), 1e-9);
    }

    @Test
    void sinAvanceNoHayRitmo() {
        Recorrido r = new Recorrido();
        assertNull(r.ritmoActual());
        r.agregar(punto(0, 0, null));
        r.agregar(punto(5, 5, null));
        assertNull(r.ritmoMedio());
    }

    @Test
    void elTcxSeLeeIgual() throws Exception {
        Recorrido r = correr(1200); // 3600 m
        ActividadTcx a = LectorTcx.leer(EscritorTcx.escribir(r));
        assertEquals(3600, a.metros(), 3);
        assertEquals(1200, a.segundos(), 1);
        assertEquals(154, a.fcMedia(), 1);
        assertNotNull(a.detalle());
        assertEquals(4, a.detalle().vueltas().size());
        assertEquals(1000, a.detalle().vueltas().get(0).metros(), 3);
        assertEquals("Running", a.detalle().deporte());
        assertEquals("ZANCADEITOR", a.detalle().dispositivo());
        assertEquals(EscritorTcx.hora(T0), a.id());
    }

    @Test
    void elTcxConPausaCuentaLaPausa() throws Exception {
        Recorrido r = new Recorrido();
        for (int s = 0; s <= 400; s++) r.agregar(punto(s, s * 3.0, null));
        r.pausar();
        r.seguir();
        for (int s = 460; s <= 860; s++) r.agregar(punto(s, 1200 + (s - 460) * 3.0, null));
        ActividadTcx a = LectorTcx.leer(EscritorTcx.escribir(r));
        assertEquals(800, a.segundos(), 1);
        assertEquals(1, a.detalle().pausas());
        assertEquals(860, a.detalle().segundosTotales(), 1);
    }
}
