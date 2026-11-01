package com.running.service.calculo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.model.Distancia;
import com.running.model.Parametros;
import com.running.model.PlanGenerado;
import com.running.model.SemanaPlan;
import com.running.model.SesionGenerada;
import com.running.model.TipoSalida;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class EditorPlanTest {

    private static final LocalDate HOY = LocalDate.of(2026, 11, 2);
    private final Tablas t = Tablas.originales();
    private final PlanGenerado plan = GeneradorPlan.generar(3,
            new Parametros(Distancia.K10, HOY.plusWeeks(11).plusDays(6), 2, 5, 170, HOY), t, null);

    private SesionGenerada primeraNoCarrera(int semana) {
        return plan.semanas().get(semana).sesiones().stream().filter(s -> !s.dia().carrera()).findFirst().orElseThrow();
    }

    @Test
    void editar_armaLaSalidaDelMenu() {
        SesionGenerada original = primeraNoCarrera(2);
        SesionGenerada nueva = EditorPlan.editar(original, TipoSalida.FUNDACION, 1, t, 330);

        assertEquals(original.id(), nueva.id());
        assertEquals(original.dia(), nueva.dia());
        assertEquals(MenuSalidas.armar(TipoSalida.FUNDACION, 1, t, 330), nueva.salida());
    }

    @Test
    void reemplazar_recalculaPlanillaYBalanceSinTocarTeoria() {
        SesionGenerada original = primeraNoCarrera(2);
        SesionGenerada nueva = EditorPlan.editar(original, TipoSalida.RECUPERACION, 1, t, null);
        PlanGenerado editado = EditorPlan.reemplazar(plan, nueva);

        SemanaPlan antes = plan.semanas().get(2);
        SemanaPlan despues = editado.semanas().get(2);
        double minutos = despues.sesiones().stream().mapToDouble(s -> s.salida().minutos()).sum();
        double baja = despues.sesiones().stream().mapToDouble(s -> s.salida().minutosBaja()).sum();
        assertEquals(minutos, despues.planilla(), 1e-9);
        assertEquals(baja / minutos, despues.balanceBaja(), 1e-9);
        assertEquals(antes.teoria(), despues.teoria());
        assertEquals(antes.semana(), despues.semana());
        assertNotEquals(antes.planilla(), despues.planilla());
        assertTrue(despues.sesiones().contains(nueva));
        assertEquals(antes.sesiones().size(), despues.sesiones().size());
    }

    @Test
    void reemplazar_noTocaLasOtrasSemanas() {
        SesionGenerada nueva = EditorPlan.editar(primeraNoCarrera(2), TipoSalida.RECUPERACION, 1, t, null);
        PlanGenerado editado = EditorPlan.reemplazar(plan, nueva);

        for (int i = 0; i < plan.semanas().size(); i++) {
            if (i != 2) assertEquals(plan.semanas().get(i), editado.semanas().get(i));
        }
        assertEquals(plan.parametros(), editado.parametros());
        assertEquals(plan.avisos(), editado.avisos());
    }

    @Test
    void editar_rechazaLaCarreraYLosNivelesInexistentes() {
        SesionGenerada carrera = plan.semanas().get(plan.semanas().size() - 1).sesiones().stream()
                .filter(s -> s.dia().carrera()).findFirst().orElseThrow();
        assertThrows(IllegalArgumentException.class,
                () -> EditorPlan.editar(carrera, TipoSalida.FUNDACION, 1, t, null));
        assertThrows(IllegalArgumentException.class,
                () -> EditorPlan.editar(primeraNoCarrera(0), TipoSalida.CARRERA, 1, t, null));
        assertThrows(IllegalArgumentException.class,
                () -> EditorPlan.editar(primeraNoCarrera(0), TipoSalida.FUNDACION, 99, t, null));
    }

    @Test
    void reemplazar_sesionDesconocida() {
        SesionGenerada ajena = new SesionGenerada("c9-s1-2026-01-01", primeraNoCarrera(0).dia(),
                primeraNoCarrera(0).salida());
        assertThrows(IllegalArgumentException.class, () -> EditorPlan.reemplazar(plan, ajena));
    }

    @Test
    void tiposYNiveles() {
        List<TipoSalida> tipos = EditorPlan.tiposEditables(t);
        assertFalse(tipos.contains(TipoSalida.CARRERA));
        assertTrue(tipos.contains(TipoSalida.TEMPO));
        List<Integer> niveles = EditorPlan.niveles(TipoSalida.FUNDACION, t);
        assertFalse(niveles.isEmpty());
        assertEquals(1, niveles.get(0));
    }
}
