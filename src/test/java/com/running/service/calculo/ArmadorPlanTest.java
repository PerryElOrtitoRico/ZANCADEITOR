package com.running.service.calculo;

import static com.running.model.PerfilVelocidad.SPEEDSTER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.running.model.BloquePrograma;
import com.running.model.Distancia;
import com.running.model.Fase;
import com.running.model.Parametros;
import com.running.model.PlanGenerado;
import com.running.model.Zonas;
import com.running.registro.BloquePlan;
import com.running.registro.PlanArchivo;
import com.running.registro.SesionPlan;
import com.running.service.ritmos.RitmosPrueba;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class ArmadorPlanTest {

    private final PlanGenerado plan = GeneradorPlan.generar(7, new Parametros(Distancia.K5, LocalDate.of(2026, 12, 16), 3, 3,
            LocalDate.of(2026, 11, 30), List.of(new BloquePrograma(Fase.BASE, 3))), Tablas.originales(),
            RitmosPrueba.ejemplo(), SPEEDSTER);

    @Test
    void conservaIdsDiasYKm() {
        PlanArchivo a = ArmadorPlan.armar(7, plan, List.of());
        assertEquals(2, a.version());
        assertEquals(3, a.semanas().size());
        assertEquals("2026-11-30", a.semanas().get(0).lunes());
        SesionPlan d3 = a.sesiones().get(2);
        assertEquals("c7-s1-d3", d3.id());
        assertEquals(1, d3.semana());
        assertEquals(3, d3.dia());
        assertEquals("LARGA", d3.rol());
        assertNull(d3.fecha());
        assertEquals(plan.semanas().get(0).sesiones().get(2).salida().km(), d3.km(), 1e-9);
    }

    @Test
    void armadorLlevaRitmosPorBloque() {
        SesionPlan larga = ArmadorPlan.armar(7, plan, List.of()).sesiones().get(2); // FUNDACION 9: Z1 · Z2 · Z1
        assertEquals(List.of(438, 403, 438), larga.bloques().stream().map(BloquePlan::ritmoMinSegKm).toList());
        assertEquals(List.of(471, 431, 471), larga.bloques().stream().map(BloquePlan::ritmoMaxSegKm).toList());
    }

    @Test
    void carreraConFechaYZonasSoloConFcu() {
        PlanArchivo a = ArmadorPlan.armar(7, plan, Zonas.desdeFcu(170));
        SesionPlan ultima = a.sesiones().get(a.sesiones().size() - 1);
        assertEquals("CARRERA", ultima.tipo());
        assertEquals("2026-12-16", ultima.fecha());
        assertEquals(5, a.zonasFc().size());
        assertEquals(0, ArmadorPlan.armar(7, plan, List.of()).zonasFc().size());
    }
}
