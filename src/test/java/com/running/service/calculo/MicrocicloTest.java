package com.running.service.calculo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.model.Distancia;
import com.running.model.Fase;
import com.running.model.Parametros;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class MicrocicloTest {

    private final Tablas t = Tablas.originales();
    // Lunes.
    private static final LocalDate LUNES = LocalDate.of(2026, 11, 2);
    private static final Semana SEMANA = new Semana(1, LUNES, Fase.BASE, false);

    private static Parametros params(int dias, LocalDate carrera) {
        return new Parametros(Distancia.K10, carrera, 1, dias, 170, LUNES);
    }

    private List<DiaPlan> repartir(int dias, int minutos) {
        return Microciclo.repartir(SEMANA, minutos, params(dias, LUNES.plusWeeks(11).plusDays(6)), t);
    }

    private static List<DayOfWeek> diasDeSemana(List<DiaPlan> plan) {
        return plan.stream().map(d -> d.fecha().getDayOfWeek()).toList();
    }

    @Test
    void dias2() {
        List<DiaPlan> plan = repartir(2, 200);

        assertEquals(List.of(DayOfWeek.TUESDAY, DayOfWeek.SUNDAY), diasDeSemana(plan));
        assertTrue(plan.get(0).duro());
        assertTrue(plan.get(1).largo());
        assertFalse(plan.get(1).duro());
    }

    @Test
    void dias3() {
        List<DiaPlan> plan = repartir(3, 200);

        assertEquals(List.of(DayOfWeek.TUESDAY, DayOfWeek.FRIDAY, DayOfWeek.SUNDAY), diasDeSemana(plan));
        assertTrue(plan.get(0).duro());
        assertTrue(plan.get(1).duro());
        assertTrue(plan.get(2).largo());
    }

    @Test
    void dias7() {
        List<DiaPlan> plan = repartir(7, 300);

        assertEquals(7, plan.size());
        assertEquals(LUNES, plan.get(0).fecha());
        assertEquals(LUNES.plusDays(6), plan.get(6).fecha());
        assertEquals(2, plan.stream().filter(DiaPlan::duro).count());
        assertEquals(1, plan.stream().filter(DiaPlan::largo).count());
        // El domingo es el día más largo (27 % de la semana).
        assertEquals(300 * 0.27, plan.get(6).minutos(), 1e-9);
    }

    @Test
    void sumaLaCarga() {
        for (int dias = 2; dias <= 7; dias++) {
            double suma = repartir(dias, 187).stream().mapToDouble(DiaPlan::minutos).sum();
            assertEquals(187, suma, 1.0, "dias=" + dias);
        }
    }

    @Test
    void carreraJueves() {
        LocalDate jueves = LUNES.plusDays(3);
        List<DiaPlan> plan = Microciclo.repartir(SEMANA, 120, params(7, jueves), t);

        assertEquals(List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY),
                diasDeSemana(plan));
        DiaPlan dia = plan.get(3);
        assertTrue(dia.carrera());
        assertEquals(0, dia.minutos(), 1e-9);
        assertFalse(dia.duro());
        assertFalse(dia.largo());
        // Los días previos conservan su parte (reparto normalizado sobre toda la semana); no se redistribuye.
        double esperado = 120 * (0.13 + 0.15 + 0.10) / 1.0;
        assertEquals(esperado, plan.stream().mapToDouble(DiaPlan::minutos).sum(), 1e-9);
        assertEquals(120 * 0.13, plan.get(0).minutos(), 1e-9);
    }

    @Test
    void carreraDomingo() {
        List<DiaPlan> plan = Microciclo.repartir(SEMANA, 200, params(7, LUNES.plusDays(6)), t);

        assertEquals(7, plan.size());
        assertTrue(plan.get(6).carrera());
        assertEquals(0, plan.get(6).minutos(), 1e-9);
        assertFalse(plan.get(6).largo());
        assertEquals(200 * 0.73, plan.stream().mapToDouble(DiaPlan::minutos).sum(), 1e-9);
    }

    @Test
    void carreraLunes_sinDiasPrevios() {
        List<DiaPlan> plan = Microciclo.repartir(SEMANA, 200, params(7, LUNES), t);

        assertEquals(1, plan.size());
        assertTrue(plan.get(0).carrera());
        assertEquals(LUNES, plan.get(0).fecha());
        assertEquals(0, plan.get(0).minutos(), 1e-9);
    }

    @Test
    void nuncaDosDurosSeguidos() {
        for (int dias = 2; dias <= 7; dias++) {
            List<DiaPlan> plan = repartir(dias, 200);
            for (int i = 1; i < plan.size(); i++) {
                boolean consecutivos = plan.get(i - 1).fecha().plusDays(1).equals(plan.get(i).fecha());
                assertFalse(consecutivos && plan.get(i - 1).duro() && plan.get(i).duro(), "dias=" + dias);
            }
        }
    }
}
