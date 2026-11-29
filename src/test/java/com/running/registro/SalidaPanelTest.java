package com.running.registro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class SalidaPanelTest {

    private static final long AHORA = 1_700_000_000_000L;

    private static SesionPlan sesion(String tipo) {
        return new SesionPlan("s1", 2, 1, "RODAJE", null, tipo, 1, 30, 4, List.of());
    }

    private static SalidaRegistro salida(Boolean borrada) {
        return new SalidaRegistro("a1", "s1", "2026-11-03T08:15:00", 1804, 3930, 150, 300, 5000, 4, null, "tcx",
                "act-1", borrada);
    }

    @Test
    void salidaNormal() {
        RegistroPanel r = SalidaPanel.convertir(salida(null), sesion("TEMPO"), null, "celu", AHORA);
        assertEquals("esfuerzo", r.tipo());
        assertEquals("running", r.fuente());
        assertEquals("run:a1", r.idEnFuente());
        assertEquals("2026-11-03", r.fecha());
        assertEquals(30, r.duracionMin());
        assertEquals("Tempo · 3,93 km · ritmo 7:39 /km · FC 150", r.resumen());
        assertEquals(4, r.esfuerzo());
        assertEquals("celu", r.dispositivo());
        assertFalse(r.borrado());
    }

    @Test
    void salidaBorrada_marcaBorrado() {
        assertTrue(SalidaPanel.convertir(salida(true), sesion("TEMPO"), null, "celu", AHORA).borrado());
    }

    @Test
    void tipoDesconocidoOExtra_esSalida() {
        assertTrue(SalidaPanel.convertir(salida(null), sesion("RARO"), null, "celu", AHORA).resumen().startsWith("Salida · "));
        assertTrue(SalidaPanel.convertir(salida(null), null, null, "celu", AHORA).resumen().startsWith("Salida · "));
    }

    @Test
    void anotacion_poneComoLlegueEnElDetalle() {
        RegistroPanel r = SalidaPanel.convertir(salida(null), null, new AnotacionSesion("s1", 5, 2, null), "celu", AHORA);
        assertTrue(r.detalleJson().contains("\"comoLlegue\":5"));
    }

    @Test
    void sinTiempoFechaRotaONula_seOmite() {
        assertNull(SalidaPanel.convertir(null, null, null, "celu", AHORA));
        assertNull(SalidaPanel.convertir(new SalidaRegistro("a", null, "2026-11-03T08:00", 0, 100, null, null, null,
                null, null, "manual", null), null, null, "celu", AHORA));
        assertNull(SalidaPanel.convertir(new SalidaRegistro("a", null, "ayer", 60, 100, null, null, null, null, null,
                "manual", null), null, null, "celu", AHORA));
    }
}
