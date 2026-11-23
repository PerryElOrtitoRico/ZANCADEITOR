package com.running.app.logica;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.running.registro.BloquePlan;
import com.running.registro.PlanArchivo;
import com.running.registro.SemanaArchivo;
import com.running.registro.SesionPlan;
import java.util.List;
import org.junit.jupiter.api.Test;

class TextosSesionTest {

    @Test
    void bloqueConRitmoIgualQueEnLaPc() {
        assertEquals("5' a 7:18–7:51", TextosSesion.bloque(new BloquePlan(1, 5.0, null, 1, null, null, 438, 471, null, null)));
        assertEquals("1,6 km a 6:44–7:29", TextosSesion.bloque(new BloquePlan(2, null, 1.6, 1, null, null, 404, 449, null, null)));
        assertEquals("6 × (1'30\" a 5:02–5:21 / 2'30\" a 7:18–7:51)",
                TextosSesion.bloque(new BloquePlan(5, 1.5, null, 6, 1, 2.5, 302, 321, 438, 471)));
        assertEquals("4 × 8' a 6:09", TextosSesion.bloque(new BloquePlan(3, 8.0, null, 4, null, null, 369, 369, null, null)));
    }

    @Test
    void tituloYLineaDelDia() {
        SesionPlan s = new SesionPlan("a", 3, 2, "RODAJE", null, "FUNDACION", 5, 40, 5.8, List.of());
        assertEquals("Semana 3 · Día 2 · Rodaje base 5 · 40 min", TextosSesion.titulo(s));
        assertEquals("Día 2 · Rodaje base 5", TextosSesion.lineaDia(s));
        SesionPlan carrera = new SesionPlan("b", 9, 0, "CARRERA", "2027-01-26", "CARRERA", 0, 0, 5, List.of());
        assertEquals("Carrera · mar 26/01", TextosSesion.titulo(carrera));
        assertEquals("Carrera · mar 26/01", TextosSesion.lineaDia(carrera));
    }

    @Test
    void faseYDistancia() {
        PlanArchivo plan = new PlanArchivo("running-plan", 2, 1, "5K", List.of(new SemanaArchivo(3, "2026-12-14", "PICO")),
                List.of(), List.of());
        assertEquals("Pico · 5,8 km · 40 min", TextosSesion.faseYDuracion(plan,
                new SesionPlan("a", 3, 2, "RODAJE", null, "FUNDACION", 5, 40, 5.8, List.of())));
        assertEquals("Pico", TextosSesion.faseYDuracion(plan,
                new SesionPlan("b", 3, 0, "CARRERA", "2026-12-20", "CARRERA", 0, 0, 5, List.of())));
    }

    @Test
    void nombreDelPlan() {
        PlanArchivo plan = new PlanArchivo("running-plan", 2, 1, "5K 2027", List.of(new SemanaArchivo(1, "2026-11-30", "BASE")),
                List.of(), List.of());
        assertEquals("5K 2027 · desde 30/11/2026", TextosSesion.nombrePlan(plan));
        assertEquals("5K 2027", TextosSesion.nombrePlan(new PlanArchivo("running-plan", 2, 1, "5K 2027", List.of(), List.of(),
                List.of())));
    }
}
