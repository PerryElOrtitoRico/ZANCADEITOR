package com.running.service.analisis;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.running.registro.BloquePlan;
import com.running.registro.PlanArchivo;
import com.running.registro.RegistroArchivo;
import com.running.registro.SalidaRegistro;
import com.running.registro.SemanaArchivo;
import com.running.registro.SesionPlan;
import java.util.List;
import org.junit.jupiter.api.Test;

class AnalisisPlanTest {

    /** 30' en Z2 a 7:00 (1:1 suave). */
    private static final List<BloquePlan> SUAVE = List.of(new BloquePlan(2, 30.0, null, 1, null, null, 400, 440, null, null));
    /** 10' Z1 + 4×(5' Z3 / 3' Z1): 10 de 42 minutos suaves. */
    private static final List<BloquePlan> TEMPO = List.of(new BloquePlan(1, 10.0, null, 1, null, null, 438, 471, null, null),
            new BloquePlan(3, 5.0, null, 4, 1, 3.0, 352, 362, 438, 471));

    private static final PlanArchivo PLAN = new PlanArchivo(PlanArchivo.FORMATO, PlanArchivo.VERSION, 1, "5K",
            List.of(new SemanaArchivo(1, "2026-11-30", "BASE"), new SemanaArchivo(2, "2026-12-07", "BASE")), List.of(),
            List.of(new SesionPlan("c1-s1-d1", 1, 1, "CALIDAD", null, "CRUCERO", 1, 42, 6.0, TEMPO),
                    new SesionPlan("c1-s1-d2", 1, 2, "RODAJE", null, "FUNDACION", 3, 30, 4.0, SUAVE),
                    new SesionPlan("c1-s2-d1", 2, 1, "RODAJE", null, "FUNDACION", 3, 30, 4.0, SUAVE),
                    new SesionPlan("c1-s2-carrera", 2, 0, "CARRERA", "2026-12-13", "CARRERA", 0, 0, 5, List.of())));

    private static SalidaRegistro hecha(String id, String idPlan, String fecha, int segundos, int metros) {
        return new SalidaRegistro(id, idPlan, fecha + "T08:00:00", segundos, metros, null, null, null, null, null, "tcx", null);
    }

    private static RegistroArchivo registro(SalidaRegistro... s) {
        return new RegistroArchivo(RegistroArchivo.FORMATO, RegistroArchivo.VERSION, List.of(s), List.of(), null, null);
    }

    @Test
    void cumplimientoEnKm() {
        AnalisisPlan.Analisis a = AnalisisPlan.analizar(PLAN, registro(hecha("a", "c1-s1-d1", "2026-11-30", 2520, 6000)));
        ResumenSemana s1 = a.semanas().get(0);
        assertEquals(10.0, s1.planillaKm(), 1e-9);
        assertEquals(6.0, s1.hechoKm(), 1e-9);
        assertEquals(0.6, s1.cumplimiento(), 1e-9);
        assertEquals(10.0 / 42, s1.balanceEstimado(), 1e-9);
    }

    @Test
    void extraCuentaEnSuSemanaYLaCarreraNo() {
        AnalisisPlan.Analisis a = AnalisisPlan.analizar(PLAN, registro(hecha("x", null, "2026-12-08", 1800, 4500),
                hecha("c", "c1-s2-carrera", "2026-12-13", 1700, 5000)));
        ResumenSemana s2 = a.semanas().get(1);
        assertEquals(4.0, s2.planillaKm(), 1e-9);
        assertEquals(4.5, s2.hechoKm(), 1e-9);
        assertEquals(0, s2.evaluable(), 1e-9);
    }

    @Test
    void fueraDelPlan() {
        AnalisisPlan.Analisis a = AnalisisPlan.analizar(PLAN, registro(hecha("x", null, "2026-12-20", 1800, 4500)));
        assertEquals(new AnalisisPlan.FueraDelPlan(1, 30, 4.5), a.fueraDelPlan());
    }
}
