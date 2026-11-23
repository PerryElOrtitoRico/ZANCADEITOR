package com.running.service.calculo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.model.Distancia;
import com.running.model.Parametros;
import com.running.model.PlanGenerado;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CalendarioAnualTest {

    private static final LocalDate HOY = LocalDate.of(2026, 11, 2);
    private static final LocalDate CARRERA = LocalDate.of(2027, 2, 14);
    private final PlanGenerado plan = GeneradorPlan.generar(3,
            new Parametros(Distancia.K10, CARRERA, 2, 5, HOY, java.util.List.of(
                    new com.running.model.BloquePrograma(com.running.model.Fase.BASE, 5),
                    new com.running.model.BloquePrograma(com.running.model.Fase.BASE, 1),
                    new com.running.model.BloquePrograma(com.running.model.Fase.PICO, 5),
                    new com.running.model.BloquePrograma(com.running.model.Fase.TAPER, 4))),
            Tablas.originales(), com.running.service.ritmos.RitmosPrueba.ejemplo(),
            com.running.model.PerfilVelocidad.SPEEDSTER);
    private final Map<Long, PlanGenerado> planes = Map.of(3L, plan);

    @Test
    void anios() {
        assertEquals(List.of(2026, 2027), CalendarioAnual.anios(planes));
        assertTrue(CalendarioAnual.anios(Map.of()).isEmpty());
    }

    @Test
    void calendario_unaFilaPorCicloQueToqueElAnio() {
        List<CalendarioAnual.Fila> filas = CalendarioAnual.calendario(2026, planes);
        assertEquals(1, filas.size());
        assertEquals(3, filas.get(0).cicloId());
        assertEquals("Ciclo 3 · 10K · carrera 14/02/2027", filas.get(0).nombre());
        assertEquals(12, filas.get(0).meses().size());
        assertTrue(CalendarioAnual.calendario(2025, planes).isEmpty());
        assertTrue(CalendarioAnual.calendario(2028, planes).isEmpty());
    }

    @Test
    void calendario_mesesConFasesYCarrera() {
        List<String> meses = CalendarioAnual.calendario(2026, planes).get(0).meses();
        for (int m = 0; m < 9; m++) assertEquals("", meses.get(m), "mes " + (m + 1));
        assertTrue(meses.get(10).startsWith("Base"), meses.get(10));   // noviembre
        assertTrue(meses.get(11).contains("Base"), meses.get(11));     // diciembre

        List<String> de2027 = CalendarioAnual.calendario(2027, planes).get(0).meses();
        assertTrue(de2027.get(0).length() > 0);
        assertTrue(de2027.get(1).contains("Taper"), de2027.get(1));    // febrero
        assertTrue(de2027.get(1).contains("carrera 14"), de2027.get(1));
        assertEquals("", de2027.get(2));
    }

    @Test
    void carga_semanasDelAnio() {
        List<CalendarioAnual.PuntoCarga> c2026 = CalendarioAnual.carga(2026, planes);
        List<CalendarioAnual.PuntoCarga> c2027 = CalendarioAnual.carga(2027, planes);
        assertEquals(plan.semanas().size(), c2026.size() + c2027.size());
        assertEquals(1, c2026.get(0).semana());
        assertEquals(3, c2026.get(0).cicloId());
        assertEquals(plan.semanas().get(0).teoriaKm(), c2026.get(0).teoriaKm(), 1e-9);
        assertEquals(plan.semanas().get(0).planillaKm(), c2026.get(0).planillaKm(), 1e-9);
        assertTrue(c2027.stream().allMatch(p -> p.lunes().getYear() == 2027));
    }
}
