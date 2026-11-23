package com.running.app.logica;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.running.registro.PlanArchivo;
import com.running.registro.RegistroArchivo;
import com.running.registro.SalidaRegistro;
import com.running.registro.SesionPlan;

import java.util.List;

import org.junit.jupiter.api.Test;

class OpcionesSalidaTest {

    /** El día {@code dia} de la semana; el id conserva la forma vieja para no reescribir las aserciones. */
    private static SesionPlan s(String fecha, int semana) {
        int dia = fecha.equals("2026-11-02") ? 1 : fecha.equals("2026-11-04") ? 2 : fecha.equals("2026-11-08") ? 3 : 1;
        return new SesionPlan("id-" + fecha, semana, dia, "LARGA", null, "LARGA", 1, 60, 8.5, List.of());
    }

    private static final PlanArchivo PLAN = new PlanArchivo("running-plan", 2, 1, "P",
            List.of(new com.running.registro.SemanaArchivo(2, "2026-11-02", "BASE"),
                    new com.running.registro.SemanaArchivo(3, "2026-11-09", "BASE")), List.of(),
            List.of(s("2026-11-02", 2), s("2026-11-04", 2), s("2026-11-08", 2), s("2026-11-11", 3)));

    private static RegistroArchivo registro(SalidaRegistro... salidas) {
        return new RegistroArchivo("running-registro", 1, List.of(salidas));
    }

    @Test
    void propuestaPrimeroLasDeLaSemanaYExtraAlFinal() {
        List<OpcionesSalida.Opcion> o = OpcionesSalida.armar(PLAN, registro(), "2026-11-04", s("2026-11-04", 2));
        assertEquals(java.util.Arrays.asList("id-2026-11-04", "id-2026-11-02", "id-2026-11-08", null),
                o.stream().map(x -> x.sesion() == null ? null : x.sesion().id()).toList());
        assertEquals(0, OpcionesSalida.indiceInicial(o, s("2026-11-04", 2)));
    }

    @Test
    void sinPropuestaArrancaEnExtra() {
        // Un martes sin sesión: se ofrecen las de su semana y queda elegida "Salida extra".
        List<OpcionesSalida.Opcion> o = OpcionesSalida.armar(PLAN, registro(), "2026-11-03", null);
        assertEquals(4, o.size());
        assertNull(o.get(3).sesion());
        assertEquals(3, OpcionesSalida.indiceInicial(o, null));
    }

    @Test
    void marcaLasSesionesQueYaTienenSalida() {
        SalidaRegistro hecha = new SalidaRegistro("m1", "id-2026-11-02", "2026-11-02T08:00:00", 60, 100, null, null, null, null, null, "manual", null);
        List<OpcionesSalida.Opcion> o = OpcionesSalida.armar(PLAN, registro(hecha), "2026-11-04", s("2026-11-04", 2));
        assertEquals(false, o.get(0).ocupada());
        assertEquals(true, o.get(1).ocupada());
        assertEquals(true, o.get(1).texto().contains("ya tiene una salida"));
    }

    @Test
    void unaSalidaBorrada_noOcupaLaSesion() {
        SalidaRegistro borrada = new SalidaRegistro("m1", "id-2026-11-02", "2026-11-02T08:00:00", 60, 100, null, null,
                null, null, null, "manual", null, true);
        List<OpcionesSalida.Opcion> o = OpcionesSalida.armar(PLAN, registro(borrada), "2026-11-04", s("2026-11-04", 2));
        assertEquals(false, o.get(1).ocupada());
    }
}
