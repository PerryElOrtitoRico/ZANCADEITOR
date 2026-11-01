package com.running.registro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class VinculadorTest {

    private static final SesionPlan JUEVES = new SesionPlan("c1-s1-2026-10-29", "2026-10-29", "FUNDACION", 1, "BASE", 40, List.of());
    private static final SesionPlan VIERNES = new SesionPlan("c1-s1-2026-10-30", "2026-10-30", "FUNDACION", 1, "BASE", 40, List.of());
    private static final SesionPlan CARRERA = new SesionPlan("c1-s2-2026-10-30x", "2026-10-30", "CARRERA", 2, "TAPER", 0, List.of());
    private static final ActividadTcx ACTIVIDAD =
            new ActividadTcx("2026-10-30T08:10:16.000Z", "2026-10-30T08:10:16.000Z", 1807, 3934, 139, 339, 4346);

    private static PlanArchivo plan(SesionPlan... sesiones) {
        return new PlanArchivo("running-plan", 1, 1, "t", List.of(), List.of(sesiones));
    }

    private static RegistroArchivo registro(SalidaRegistro... salidas) {
        return new RegistroArchivo("running-registro", 1, List.of(salidas));
    }

    private static SalidaRegistro salida(String id, String idPlan, String idActividad) {
        return new SalidaRegistro(id, idPlan, "2026-10-30T08:00:00", 1800, 4000, null, null, null, null, null, "tcx", idActividad);
    }

    @Test
    void proponeLaDeEsaFecha() {
        assertEquals(VIERNES, Vinculador.proponer(ACTIVIDAD, plan(JUEVES, VIERNES), registro()).orElseThrow());
    }

    @Test
    void descanso_noPropone() {
        assertTrue(Vinculador.proponer(ACTIVIDAD, plan(JUEVES), registro()).isEmpty());
    }

    @Test
    void yaOcupada_noPropone() {
        RegistroArchivo ocupado = registro(salida("u-1", VIERNES.id(), null));

        assertTrue(Vinculador.proponer(ACTIVIDAD, plan(VIERNES), ocupado).isEmpty());
    }

    @Test
    void mismaActividad_siguePudiendoVincularse() {
        RegistroArchivo propio = registro(salida("act:" + ACTIVIDAD.id(), VIERNES.id(), ACTIVIDAD.id()));

        assertEquals(VIERNES, Vinculador.proponer(ACTIVIDAD, plan(VIERNES), propio).orElseThrow());
    }

    @Test
    void carrera_sePropone() {
        assertEquals(CARRERA, Vinculador.proponer(ACTIVIDAD, plan(CARRERA), registro()).orElseThrow());
    }

    @Test
    void unaSalidaBorrada_noOcupaLaSesion() {
        PlanArchivo plan = new PlanArchivo(PlanArchivo.FORMATO, PlanArchivo.VERSION, 1, "10K", List.of(),
                List.of(new SesionPlan("s1", "2026-10-30", "FUNDACION", 1, "BASE", 30, List.of())));
        ActividadTcx a = new ActividadTcx("2026-10-30T08:10:16.000Z", "2026-10-30T08:10:16.000Z", 1807, 3934, 139, 339,
                4346);
        SalidaRegistro borrada = new SalidaRegistro("otra", "s1", "2026-10-30T07:00:00", 600, 1000, null, null, null,
                null, null, "manual", null, true);
        RegistroArchivo registro = new RegistroArchivo(RegistroArchivo.FORMATO, RegistroArchivo.VERSION,
                List.of(borrada));

        assertEquals("s1", Vinculador.proponer(a, plan, registro).orElseThrow().id());
    }
}
