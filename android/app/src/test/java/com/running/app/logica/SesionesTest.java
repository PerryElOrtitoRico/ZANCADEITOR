package com.running.app.logica;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.running.registro.PlanArchivo;
import com.running.registro.SesionPlan;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

class SesionesTest {

    private static SesionPlan s(String fecha, int semana) {
        return new SesionPlan("id-" + fecha, fecha, "LARGA", semana, "BASE", 60, List.of());
    }

    /** Semana 1: vie 30/10; semana 2: mié 4/11 y dom 8/11; semana 3: dom 15/11. Desordenado a propósito. */
    private static PlanArchivo plan() {
        return new PlanArchivo("running-plan", 1, 7, "Media", List.of(), List.of(
                s("2026-11-08", 2), s("2026-10-30", 1), s("2026-11-04", 2), s("2026-11-15", 3)));
    }

    @Test
    void deSemanaDevuelveLasSesionesOrdenadasPorFecha() {
        assertEquals(List.of("2026-11-04", "2026-11-08"),
                Sesiones.deSemana(plan(), 2).stream().map(SesionPlan::fecha).toList());
        assertEquals(List.of(), Sesiones.deSemana(plan(), 9));
    }

    @Test
    void semanaDeHoy() {
        PlanArchivo p = plan();
        // Semana 1 corre del lunes 26/10 al domingo 1/11; la 2, del 2/11 al 8/11.
        assertEquals(1, Sesiones.semanaDe(p, LocalDate.of(2026, 10, 30)));
        assertEquals(2, Sesiones.semanaDe(p, LocalDate.of(2026, 11, 2)));
        assertEquals(2, Sesiones.semanaDe(p, LocalDate.of(2026, 11, 8)));
        // Un día sin sesión de la semana 3 (lunes 9/11 a domingo 15/11) igual cae en esa semana.
        assertEquals(3, Sesiones.semanaDe(p, LocalDate.of(2026, 11, 10)));
    }

    @Test
    void siHayUnaSesionEseDiaManda_suSemana() {
        // Un plan armado a mano puede no respetar lunes a domingo: la semana que dice la sesión es la que vale.
        PlanArchivo p = new PlanArchivo("running-plan", 1, 1, "Ejemplo", List.of(),
                List.of(s("2026-10-30", 1), s("2026-11-08", 1)));
        assertEquals(1, Sesiones.semanaDe(p, LocalDate.of(2026, 11, 8)));
    }

    @Test
    void semanaDeHoyFueraDelPlanSeAjustaALosExtremos() {
        assertEquals(1, Sesiones.semanaDe(plan(), LocalDate.of(2026, 9, 1)));
        assertEquals(3, Sesiones.semanaDe(plan(), LocalDate.of(2027, 3, 1)));
    }

    @Test
    void semanaDeHoyEnUnPlanSinSesiones() {
        PlanArchivo vacio = new PlanArchivo("running-plan", 1, 7, "Media", List.of(), List.of());
        assertEquals(1, Sesiones.semanaDe(vacio, LocalDate.of(2026, 11, 1)));
    }

    @Test
    void sesionInicialEsLaDeHoyOLaSiguiente() {
        List<SesionPlan> semana2 = Sesiones.deSemana(plan(), 2);
        assertEquals("2026-11-04", Sesiones.sesionInicial(semana2, LocalDate.of(2026, 11, 4)).fecha());
        assertEquals("2026-11-08", Sesiones.sesionInicial(semana2, LocalDate.of(2026, 11, 5)).fecha());
        // Pasada la última de la semana, se queda con la última.
        assertEquals("2026-11-08", Sesiones.sesionInicial(semana2, LocalDate.of(2026, 11, 20)).fecha());
        // Antes de la primera, la primera.
        assertEquals("2026-11-04", Sesiones.sesionInicial(semana2, LocalDate.of(2026, 11, 2)).fecha());
        assertNull(Sesiones.sesionInicial(List.of(), LocalDate.of(2026, 11, 2)));
    }
}
