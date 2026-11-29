package com.running.panel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.registro.AnotacionSesion;
import com.running.registro.SalidaRegistro;
import com.running.registro.SesionPlan;
import com.running.service.analisis.Marca;
import java.util.List;
import org.junit.jupiter.api.Test;
import panel.core.Registro;

class SalidaAPanelTest {

    private static final long AHORA = 1_700_000_000_000L;

    static SesionPlan sesion(String tipo) {
        return new SesionPlan("s1", 2, 1, "RODAJE", null, tipo, 1, 30, 4, List.of());
    }

    /** 3930 m en 1804 s: ritmo 459 s/km (7:39). */
    static SalidaRegistro salida(String id, Integer comoTermine) {
        return new SalidaRegistro(id, "s1", "2026-11-03T08:15:00", 1804, 3930, 150, 300, 5000, comoTermine, null,
                "tcx", "act-1");
    }

    @Test
    void salidaNormal() {
        var res = SalidaAPanel.convertir(salida("a1", 4), sesion("TEMPO"), "pc", AHORA);

        assertNull(res.omitida());
        Registro r = res.registro();
        assertEquals("esfuerzo", r.tipo());
        assertEquals("running", r.area());
        assertEquals("running", r.fuente());
        assertEquals("run:a1", r.idEnFuente());
        assertEquals("2026-11-03", r.fecha());
        assertEquals(30, r.duracionMin());
        assertEquals(4, r.esfuerzo());
        var d = com.google.gson.JsonParser.parseString(r.detalleJson()).getAsJsonObject();
        assertEquals(0, d.getAsJsonArray("intervalos").size());
        assertEquals(3.93, d.get("km").getAsDouble(), 0.0001);
        assertEquals("7:39", d.get("ritmo").getAsString());
        assertEquals("30:04", d.get("duracion").getAsString());
        assertEquals(150, d.get("fcMedia").getAsInt());
        assertEquals("pc", r.dispositivo());
        assertEquals(AHORA, r.actualizadoEn());
        assertTrue(!r.borrado());
        assertEquals(List.of(), r.errores());
    }

    @Test
    void resumenCorrecto() {
        var r = SalidaAPanel.convertir(salida("a1", 3), sesion("TEMPO"), "pc", AHORA).registro();
        assertEquals("Tempo · 3,93 km · ritmo 7:39 /km · FC 150", r.resumen());
    }

    @Test
    void salidaExtra_tipoSalida() {
        var r = SalidaAPanel.convertir(salida("a1", 3), null, "pc", AHORA).registro();
        assertEquals("Salida · 3,93 km · ritmo 7:39 /km · FC 150", r.resumen());
    }

    @Test
    void tipoDesconocido_tipoSalida() {
        var r = SalidaAPanel.convertir(salida("a1", 3), sesion("RARO"), "pc", AHORA).registro();
        assertTrue(r.resumen().startsWith("Salida · "));
    }

    @Test
    void sinComoTermine_esfuerzoVacio() {
        assertNull(SalidaAPanel.convertir(salida("a1", null), sesion("TEMPO"), "pc", AHORA).registro().esfuerzo());
        assertNull(SalidaAPanel.convertir(salida("a1", 9), sesion("TEMPO"), "pc", AHORA).registro().esfuerzo());
    }

    @Test
    void sinDistancia_resumenSinRitmo() {
        var s = new SalidaRegistro("a1", null, "2026-11-03T08:15:00", 600, 0, null, null, null, null, null, "manual",
                null);
        var r = SalidaAPanel.convertir(s, null, "pc", AHORA).registro();
        assertEquals("Salida · 0,00 km", r.resumen());
        assertEquals(10, r.duracionMin());
    }

    @Test
    void reenviar_mismoId() {
        var a = SalidaAPanel.convertir(salida("a1", 3), sesion("TEMPO"), "pc", AHORA).registro();
        var b = SalidaAPanel.convertir(salida("a1", 3), sesion("TEMPO"), "pc", AHORA + 5_000).registro();
        assertEquals(a.idEnFuente(), b.idEnFuente());
        assertEquals(AHORA + 5_000, b.actualizadoEn());
    }

    @Test
    void sinSegundosValidos_omitida_yNoLanza() {
        for (int segundos : new int[]{0, -5}) {
            var s = new SalidaRegistro("a1", null, "2026-11-03T08:15:00", segundos, 1000, null, null, null, null,
                    null, "manual", null);
            var res = SalidaAPanel.convertir(s, null, "pc", AHORA);
            assertNull(res.registro());
            assertNotNull(res.omitida());
        }
    }

    @Test
    void datosRotos_omitida_yNoLanza() {
        var sinFecha = new SalidaRegistro("a1", null, "no-es-fecha", 600, 1000, null, null, null, null, null,
                "manual", null);
        assertNull(SalidaAPanel.convertir(sinFecha, null, "pc", AHORA).registro());
        var nula = new SalidaRegistro("a1", null, null, 600, 1000, null, null, null, null, null, "manual", null);
        assertNotNull(SalidaAPanel.convertir(nula, null, "pc", AHORA).omitida());
        assertNotNull(SalidaAPanel.convertir(null, null, "pc", AHORA).omitida());
    }

    @Test
    void resultadoDeRitmo() {
        Registro r = SalidaAPanel.resultadoRitmo(new Marca(21.1, 330, "2026-11-03", "a1"), "pc", AHORA);
        assertEquals("resultado", r.tipo());
        assertEquals("running", r.area());
        assertEquals("running", r.fuente());
        assertEquals("ritmo:21.1", r.metrica());
        assertEquals(330.0, r.valor());
        assertEquals("2026-11-03", r.fecha());
        assertNull(r.duracionMin());
        assertNull(r.esfuerzo());
        assertEquals(List.of(), r.errores());
        assertEquals("ritmo:5", SalidaAPanel.resultadoRitmo(new Marca(5.0, 300, "2026-11-03", "a1"), "pc", AHORA)
                .metrica());
    }

    @Test
    void salidaBorrada_seConvierteEnRegistroBorrado() {
        var borrada = new SalidaRegistro("a1", "s1", "2026-11-03T08:15:00", 1804, 3930, 150, 300, 5000, 4, null, "tcx",
                "act-1", true);

        Registro r = SalidaAPanel.convertir(borrada, sesion("TEMPO"), "pc", AHORA).registro();

        assertTrue(r.borrado());
        assertEquals("run:a1", r.idEnFuente());
        assertEquals(List.of(), r.errores());
    }

    @Test
    void anotacion_agregaComoLlegueAlDetalleYElEsfuerzoSigueSiendoComoTermine() {
        var r = SalidaAPanel.convertir(salida("a1", 4), sesion("TEMPO"), new AnotacionSesion("s1", 5, 2, "x"), "pc",
                AHORA).registro();
        assertEquals(5, com.google.gson.JsonParser.parseString(r.detalleJson()).getAsJsonObject().get("comoLlegue")
                .getAsInt());
        assertEquals(4, r.esfuerzo());
        assertEquals(List.of(), r.errores());
    }

    @Test
    void anotacionSinComoLlegue_dejaElDetalleIgual() {
        var r = SalidaAPanel.convertir(salida("a1", 4), sesion("TEMPO"), new AnotacionSesion("s1", null, 2, "x"), "pc",
                AHORA).registro();
        var d = com.google.gson.JsonParser.parseString(r.detalleJson()).getAsJsonObject();
        assertEquals(0, d.getAsJsonArray("intervalos").size());
        assertEquals(3.93, d.get("km").getAsDouble(), 0.0001);
        assertEquals("7:39", d.get("ritmo").getAsString());
        assertEquals("30:04", d.get("duracion").getAsString());
        assertEquals(150, d.get("fcMedia").getAsInt());
    }
}
