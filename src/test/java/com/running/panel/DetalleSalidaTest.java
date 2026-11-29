package com.running.panel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.running.registro.AnotacionSesion;
import com.running.registro.SalidaRegistro;
import java.util.List;
import org.junit.jupiter.api.Test;

class DetalleSalidaTest {

    private static SalidaRegistro salida(int segundos, int metros, Integer fc) {
        return new SalidaRegistro("a1", "s1", "2026-11-03T08:15:00", segundos, metros, fc, 300, 5000, 4, null, "tcx",
                "act-1");
    }

    private static JsonObject json(String texto) {
        return JsonParser.parseString(texto).getAsJsonObject();
    }

    @Test
    void duracion_minutosYSegundos() {
        assertEquals("0:00", DetalleSalida.duracion(0));
        assertEquals("0:59", DetalleSalida.duracion(59));
        assertEquals("30:04", DetalleSalida.duracion(1804));
        assertEquals("59:59", DetalleSalida.duracion(3599));
    }

    @Test
    void duracion_horas() {
        assertEquals("1:00:00", DetalleSalida.duracion(3600));
        assertEquals("1:02:05", DetalleSalida.duracion(3725));
        assertEquals("2:30:00", DetalleSalida.duracion(9000));
    }

    @Test
    void detalle_conFcYAnotacion() {
        JsonObject j = json(DetalleSalida.detalle(salida(1804, 3930, 150), new AnotacionSesion("s1", 5, 2, "x")));
        assertEquals(0, j.getAsJsonArray("intervalos").size());
        assertEquals(3.93, j.get("km").getAsDouble(), 0.0001);
        assertEquals("7:39", j.get("ritmo").getAsString());
        assertEquals("30:04", j.get("duracion").getAsString());
        assertEquals(150, j.get("fcMedia").getAsInt());
        assertEquals(5, j.get("comoLlegue").getAsInt());
    }

    @Test
    void detalle_sinFcNiAnotacion_noTraeEsasClaves() {
        JsonObject j = json(DetalleSalida.detalle(salida(1804, 3930, null), null));
        assertFalse(j.has("fcMedia"));
        assertFalse(j.has("comoLlegue"));
        assertTrue(j.has("km"));
        assertTrue(j.has("ritmo"));
        assertEquals(List.of("intervalos", "km", "ritmo", "duracion"), List.copyOf(j.keySet()));
    }

    @Test
    void detalle_anotacionSinComoLlegue() {
        JsonObject j = json(DetalleSalida.detalle(salida(600, 1000, 140), new AnotacionSesion("s1", null, 2, "x")));
        assertFalse(j.has("comoLlegue"));
        assertEquals(140, j.get("fcMedia").getAsInt());
    }

    @Test
    void detalle_sinMetros_sinRitmo() {
        JsonObject j = json(DetalleSalida.detalle(salida(600, 0, null), null));
        assertFalse(j.has("ritmo"));
        assertEquals(0.0, j.get("km").getAsDouble(), 0.0001);
        assertEquals("10:00", j.get("duracion").getAsString());
    }

    @Test
    void detalle_kmRedondeadoADosDecimales() {
        assertEquals(10.01, json(DetalleSalida.detalle(salida(3600, 10006, null), null)).get("km").getAsDouble(),
                0.0001);
        assertEquals("1:00:00", json(DetalleSalida.detalle(salida(3600, 10006, null), null)).get("duracion")
                .getAsString());
    }
}
