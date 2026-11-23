package com.running.service.calculo;

import static com.running.model.PerfilVelocidad.SPEEDSTER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.running.model.BloquePrograma;
import com.running.model.Distancia;
import com.running.model.Fase;
import com.running.model.Parametros;
import com.running.model.PlanGenerado;
import com.running.model.RitmosMcMillan;
import com.running.model.SemanaPlan;
import com.running.model.SesionGenerada;
import com.running.model.TipoSalida;
import com.running.service.ritmos.RitmosPrueba;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class EditorPlanTest {

    private final Tablas t = Tablas.originales();
    private final RitmosMcMillan r = RitmosPrueba.ejemplo();
    private final PlanGenerado plan = GeneradorPlan.generar(1, new Parametros(Distancia.K5, LocalDate.of(2026, 12, 16),
            3, 3, LocalDate.of(2026, 11, 30), List.of(new BloquePrograma(Fase.BASE, 3))), t, r, SPEEDSTER);

    @Test
    void editarArmaLaSalidaDelMenuEnElMismoDia() {
        SesionGenerada original = plan.semanas().get(0).sesiones().get(1);
        SesionGenerada nueva = EditorPlan.editar(original, TipoSalida.TEMPO, 2, t, r, SPEEDSTER);
        assertEquals(original.id(), nueva.id());
        assertSame(original.dia(), nueva.dia());
        assertEquals(MenuSalidas.armar(TipoSalida.TEMPO, 2, t, r, SPEEDSTER), nueva.salida());
    }

    @Test
    void reemplazarRecalculaPlanillaYBalanceSinTocarTeoria() {
        SesionGenerada original = plan.semanas().get(0).sesiones().get(1);
        SesionGenerada nueva = EditorPlan.editar(original, TipoSalida.FUNDACION, 1, t, r, SPEEDSTER);
        SemanaPlan antes = plan.semanas().get(0);
        SemanaPlan despues = EditorPlan.reemplazar(plan, nueva).semanas().get(0);
        assertEquals(antes.teoriaKm(), despues.teoriaKm());
        assertEquals(antes.planillaKm() - original.salida().km() + nueva.salida().km(), despues.planillaKm(), 1e-9);
        double minutos = despues.sesiones().stream().mapToDouble(s -> s.salida().minutos()).sum();
        double baja = despues.sesiones().stream().mapToDouble(s -> s.salida().minutosBaja()).sum();
        assertEquals(baja / minutos, despues.balanceBaja(), 1e-9);
        assertSame(plan.semanas().get(1), EditorPlan.reemplazar(plan, nueva).semanas().get(1));
    }

    @Test
    void laCarreraNoSeEdita() {
        SesionGenerada carrera = plan.semanas().get(2).sesiones().get(2);
        assertThrows(IllegalArgumentException.class, () -> EditorPlan.editar(carrera, TipoSalida.TEMPO, 1, t, r, SPEEDSTER));
    }

    @Test
    void tiposEditablesSonLosNueveDelMenu() {
        assertEquals(9, EditorPlan.tiposEditables(t).size());
    }
}
