package com.running.app.logica;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.running.registro.PlanArchivo;
import com.running.registro.RegistroArchivo;
import com.running.registro.SalidaRegistro;
import com.running.registro.SemanaArchivo;
import com.running.registro.SesionPlan;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class SesionesTest {

    static SesionPlan dia(int semana, int dia) {
        return new SesionPlan("c1-s" + semana + "-d" + dia, semana, dia, "RODAJE", null, "FUNDACION", 3, 30, 4.3, List.of());
    }

    static final SesionPlan CARRERA = new SesionPlan("c1-s2-carrera", 2, 0, "CARRERA", "2026-12-09", "CARRERA", 0, 0, 5,
            List.of());

    static PlanArchivo plan() {
        return new PlanArchivo(PlanArchivo.FORMATO, PlanArchivo.VERSION, 1, "5K",
                List.of(new SemanaArchivo(1, "2026-11-30", "BASE"), new SemanaArchivo(2, "2026-12-07", "TAPER")), List.of(),
                List.of(CARRERA, dia(1, 3), dia(1, 1), dia(1, 2), dia(2, 1)));
    }

    private static RegistroArchivo registro(String... idsHechos) {
        List<SalidaRegistro> salidas = new java.util.ArrayList<>();
        for (String id : idsHechos) {
            salidas.add(new SalidaRegistro("h-" + id, id, "2026-11-30T08:00:00", 1800, 5000, null, null, null, null, null,
                    "tcx", null));
        }
        return new RegistroArchivo(RegistroArchivo.FORMATO, RegistroArchivo.VERSION, salidas);
    }

    @Test
    void deSemanaOrdenaPorDiaConLaCarreraAlFinal() {
        assertEquals(List.of("c1-s1-d1", "c1-s1-d2", "c1-s1-d3"),
                Sesiones.deSemana(plan(), 1).stream().map(SesionPlan::id).toList());
        assertEquals(List.of("c1-s2-d1", "c1-s2-carrera"), Sesiones.deSemana(plan(), 2).stream().map(SesionPlan::id).toList());
        assertEquals(List.of(), Sesiones.deSemana(plan(), 9));
    }

    @Test
    void semanaDeHoyPorLunes() {
        assertEquals(1, Sesiones.semanaDe(plan(), LocalDate.of(2026, 12, 6)));
        assertEquals(2, Sesiones.semanaDe(plan(), LocalDate.of(2026, 12, 7)));
    }

    @Test
    void semanaDeHoyFueraDelPlanSeAjustaALosExtremos() {
        assertEquals(1, Sesiones.semanaDe(plan(), LocalDate.of(2026, 9, 1)));
        assertEquals(2, Sesiones.semanaDe(plan(), LocalDate.of(2027, 3, 1)));
        assertEquals(1, Sesiones.semanaDe(new PlanArchivo(PlanArchivo.FORMATO, 2, 1, "x", List.of(), List.of(), List.of()),
                LocalDate.of(2026, 11, 1)));
    }

    @Test
    void sesionInicialEsElPrimerDiaPendiente() {
        List<SesionPlan> semana1 = Sesiones.deSemana(plan(), 1);
        assertEquals("c1-s1-d1", Sesiones.sesionInicial(semana1, registro()).id());
        assertEquals("c1-s1-d2", Sesiones.sesionInicial(semana1, registro("c1-s1-d1")).id());
        assertEquals("c1-s1-d3", Sesiones.sesionInicial(semana1, registro("c1-s1-d1", "c1-s1-d2", "c1-s1-d3")).id());
        assertNull(Sesiones.sesionInicial(List.of(), registro()));
    }

    @Test
    void hechaSoloConUnaSalidaDeEsaSesion() {
        List<SesionPlan> semana1 = Sesiones.deSemana(plan(), 1);
        assertTrue(Sesiones.hecha(semana1.get(0), registro("c1-s1-d1")));
        assertFalse(Sesiones.hecha(semana1.get(1), registro("c1-s1-d1")));
    }

    @Test
    void primeraFechaEsElPrimerLunes() {
        assertEquals("2026-11-30", Sesiones.primeraFecha(plan()));
    }
}
