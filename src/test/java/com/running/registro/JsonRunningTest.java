package com.running.registro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class JsonRunningTest {

    @Test
    void plan_idaYVuelta() {
        PlanArchivo plan = new PlanArchivo("running-plan", 2, 7L, "Media maratón",
                List.of(new SemanaArchivo(1, "2026-11-30", "BASE")),
                List.of(new ZonaPlan(1, "Aeróbica baja", 128, 136, null), new ZonaPlan(5, "Velocidad", 180, null, null)),
                List.of(new SesionPlan("c7-s1-d1", 1, 1, "CALIDAD", null, "SERIES_CORTAS", 3, 45.5, 7.1,
                        List.of(new BloquePlan(1, 10.0, null, 1, null, null, 438, 471, null, null),
                                new BloquePlan(4, null, 0.4, 6, 1, 1.5, 323, 338, 438, 471)))));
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
        String json = "{\"formato\":\"running-plan\",\"version\":3,\"cicloId\":1,\"sesiones\":[]}";

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> JsonRunning.planDeJson(json));
        assertTrue(e.getMessage().contains("versión más nueva"), e.getMessage());
    }

    @Test
    void tipoEquivocado_lanzaIllegalArgument() {
        String json = "{\"formato\":\"running-registro\",\"version\":1,\"salidas\":{\"a\":1}}";
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> JsonRunning.registroDeJson(json));
        assertTrue(e.getMessage().contains("dañado"), e.getMessage());

        String plan = "{\"formato\":\"running-plan\",\"version\":2,\"cicloId\":\"x\"}";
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
        PlanArchivo p = JsonRunning.planDeJson("{\"formato\":\"running-plan\",\"version\":2,\"cicloId\":1}");
        assertEquals(List.of(), p.sesiones());
        assertEquals(List.of(), p.zonasFc());
        assertEquals(List.of(), p.semanas());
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

    @Test
    void planVersion1SeRechaza() {
        IllegalArgumentException e = org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> JsonRunning.planDeJson("{\"formato\":\"running-plan\",\"version\":1,\"cicloId\":1}"));
        assertEquals("Este plan es de una versión vieja de ZANCADEITOR: generalo de nuevo en la PC.", e.getMessage());
    }

    private static final DetalleTcx DETALLE = new DetalleTcx("Running", "RunnerUp", "nota", 2447, 10, 52, 51, null, null,
            List.of(new VueltaTcx("2026-11-28T20:51:04", 300, 740, "Resting", null, null, null, 3, 4),
                    new VueltaTcx("2026-11-28T20:56:03", 605, 1609, "Active", 160, 175, 170, 16, 14)));

    @Test
    void registro_conservaElDetalleDelTcx() {
        SalidaRegistro s = new SalidaRegistro("act:x", null, "2026-11-28T20:51:02", 2276, 6043, null, null, null, null,
                null, "tcx", "x", null, DETALLE);
        RegistroArchivo vuelta = JsonRunning.registroDeJson(JsonRunning.aJson(
                new RegistroArchivo(RegistroArchivo.FORMATO, RegistroArchivo.VERSION, List.of(s))));
        assertEquals(DETALLE, vuelta.salidas().get(0).detalle());
        assertEquals(DETALLE, JsonRunning.detalleDeJson(JsonRunning.detalleAJson(DETALLE)));
        // Lo borrado y lo corregido a mano conservan el detalle
        RegistroArchivo borrado = RegistroMutable.borrar(vuelta, "act:x");
        assertEquals(DETALLE, borrado.salidas().get(0).detalle());
        assertEquals(DETALLE, RegistroMutable.corregida(s, "2026-11-28", 2300, 6000, null, 3, "ok").detalle());
    }

    @Test
    void registro_sinDetalle_esNull() {
        String json = "{\"formato\":\"running-registro\",\"version\":1,\"salidas\":[{\"id\":\"m\",\"inicio\":"
                + "\"2026-11-28T08:00:00\",\"segundos\":1800,\"metros\":5000,\"origen\":\"manual\"}]}";
        assertEquals(null, JsonRunning.registroDeJson(json).salidas().get(0).detalle());
        assertEquals(null, JsonRunning.detalleDeJson("no es json {"));
    }

    @Test
    void planViejoSinCalzado() {
        String json = "{\"formato\":\"running-plan\",\"version\":2,\"cicloId\":1,\"titulo\":\"t\","
                + "\"semanas\":[],\"zonasFc\":[],\"sesiones\":[]}";
        PlanArchivo p = JsonRunning.planDeJson(json);
        assertEquals(List.of(), p.calzado());
        assertEquals(List.of(), p.salidasContadas());
    }

    @Test
    void registroConZapatillaIdaYVuelta() {
        RegistroArchivo registro = new RegistroArchivo("running-registro", 1, List.of(
                new SalidaRegistro("u-1", null, "2026-11-01T09:00:00", 1800, 4000, null, null, null, null, null,
                        "manual", null, null, null, "z1")));
        RegistroArchivo vuelta = JsonRunning.registroDeJson(JsonRunning.aJson(registro));
        assertEquals("z1", vuelta.salidas().get(0).idZapatilla());
    }
}
