package com.running.registro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class JsonRunningTest {

    @Test
    void plan_idaYVuelta() {
        PlanArchivo plan = new PlanArchivo("running-plan", 1, 7L, "Media maratón",
                List.of(new ZonaPlan(1, "Aeróbica baja", 128, 136, 400), new ZonaPlan(5, "Velocidad", 180, null, null)),
                List.of(new SesionPlan("c7-s1-2026-11-03", "2026-11-03", "SERIES_CORTAS", 1, "BASE", 45.5,
                        List.of(new BloquePlan(1, 10.0, null, 1, null, null),
                                new BloquePlan(4, null, 0.4, 6, 1, 1.5)))));

        PlanArchivo vuelta = JsonRunning.planDeJson(JsonRunning.aJson(plan));

        assertEquals(plan, vuelta);
    }

    @Test
    void registro_idaYVuelta() {
        RegistroArchivo registro = new RegistroArchivo("running-registro", 1, List.of(
                new SalidaRegistro("act:2026-10-30T08:10:16.000Z", "c7-s1-2026-10-30", "2026-10-30T08:10:16.000Z",
                        1807, 3934, 139, 339, 4346, 4, "Bien", "tcx", "2026-10-30T08:10:16.000Z"),
                new SalidaRegistro("u-1", null, "2026-11-01T09:00:00", 1800, 4000, null, null, null, null, null,
                        "manual", null)));

        RegistroArchivo vuelta = JsonRunning.registroDeJson(JsonRunning.aJson(registro));

        assertEquals(registro, vuelta);
    }

    @Test
    void registro_conCicloYFechaDeExportacion() {
        RegistroArchivo registro = new RegistroArchivo("running-registro", 1, List.of(), List.of(), 7L,
                "2026-11-06T21:15:00");
        assertEquals(registro, JsonRunning.registroDeJson(JsonRunning.aJson(registro)));
    }

    @Test
    void formatoAjeno_lanza() {
        String registro = JsonRunning.aJson(new RegistroArchivo("running-registro", 1, List.of()));

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> JsonRunning.planDeJson(registro));
        assertTrue(e.getMessage().contains("no es un plan de ZANCADEITOR"), e.getMessage());
        assertThrows(IllegalArgumentException.class, () -> JsonRunning.planDeJson("esto no es json {"));
        assertThrows(IllegalArgumentException.class, () -> JsonRunning.registroDeJson("[1,2]"));
    }

    @Test
    void versionNueva_lanza() {
        String json = "{\"formato\":\"running-plan\",\"version\":2,\"cicloId\":1,\"zonas\":[],\"sesiones\":[]}";

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> JsonRunning.planDeJson(json));
        assertTrue(e.getMessage().contains("versión más nueva"), e.getMessage());
    }

    @Test
    void tipoEquivocado_lanzaIllegalArgument() {
        String json = "{\"formato\":\"running-registro\",\"version\":1,\"salidas\":{\"a\":1}}";
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> JsonRunning.registroDeJson(json));
        assertTrue(e.getMessage().contains("dañado"), e.getMessage());

        String plan = "{\"formato\":\"running-plan\",\"version\":1,\"cicloId\":\"x\"}";
        e = assertThrows(IllegalArgumentException.class, () -> JsonRunning.planDeJson(plan));
        assertTrue(e.getMessage().contains("dañado"), e.getMessage());

        String version = "{\"formato\":\"running-plan\",\"version\":0}";
        e = assertThrows(IllegalArgumentException.class, () -> JsonRunning.planDeJson(version));
        assertTrue(e.getMessage().contains("dañado"), e.getMessage());
    }

    @Test
    void sinSalidas_listaVacia() {
        RegistroArchivo r = JsonRunning.registroDeJson("{\"formato\":\"running-registro\",\"version\":1}");
        assertEquals(List.of(), r.salidas());
    }

    @Test
    void sinSesiones_listaVacia() {
        PlanArchivo p = JsonRunning.planDeJson("{\"formato\":\"running-plan\",\"version\":1,\"cicloId\":1}");
        assertEquals(List.of(), p.sesiones());
        assertEquals(List.of(), p.zonas());
    }

    @Test
    void registro_borradaIdaYVueltaYAusenteSiEsNula() {
        SalidaRegistro borrada = new SalidaRegistro("u-2", null, "2026-11-02T09:00:00", 1800, 4000, null, null, null,
                null, null, "manual", null, true);
        SalidaRegistro normal = new SalidaRegistro("u-1", null, "2026-11-01T09:00:00", 1800, 4000, null, null, null,
                null, null, "manual", null);
        RegistroArchivo registro = new RegistroArchivo("running-registro", 1, List.of(normal, borrada));

        String json = JsonRunning.aJson(registro);
        RegistroArchivo vuelta = JsonRunning.registroDeJson(json);

        assertEquals(registro, vuelta);
        assertTrue(vuelta.salidas().get(1).estaBorrada());
        assertTrue(!vuelta.salidas().get(0).estaBorrada());
        // sin la marca, el archivo es igual al de antes (mismo formato, misma versión)
        assertEquals(1, json.split("\"borrada\"", -1).length - 1);
        assertEquals(1, vuelta.version());
        assertEquals(List.of(normal), vuelta.vigentes());
    }

    @Test
    void sinAnotaciones_listaVacia() {
        RegistroArchivo r = JsonRunning.registroDeJson("{\"formato\":\"running-registro\",\"version\":1,\"salidas\":[]}");
        assertEquals(List.of(), r.anotaciones());
        assertEquals(1, r.version());
    }

    @Test
    void anotaciones_idaYVuelta() {
        RegistroArchivo registro = new RegistroArchivo("running-registro", 1, List.of(),
                List.of(new AnotacionSesion("c1-s1", 5, null, "con viento")));
        RegistroArchivo vuelta = JsonRunning.registroDeJson(JsonRunning.aJson(registro));
        assertEquals(registro, vuelta);
    }
}
