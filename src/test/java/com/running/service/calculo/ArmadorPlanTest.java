package com.running.service.calculo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.model.Distancia;
import com.running.model.Parametros;
import com.running.model.PlanGenerado;
import com.running.model.SemanaPlan;
import com.running.model.SesionGenerada;
import com.running.model.Zonas;
import com.running.registro.PlanArchivo;
import com.running.registro.SesionPlan;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class ArmadorPlanTest {

    private static final LocalDate HOY = LocalDate.of(2026, 11, 2);
    private final Tablas t = Tablas.originales();

    private PlanGenerado generar() {
        Parametros p = new Parametros(Distancia.K10, HOY.plusWeeks(9).plusDays(6), 1, 4, 170, HOY);
        return GeneradorPlan.generar(7, p, t, null);
    }

    @Test
    void conservaIdsYBloques() {
        PlanGenerado plan = generar();
        PlanArchivo archivo = ArmadorPlan.armar(7, plan, Zonas.desdeFcu(170));

        List<SesionGenerada> origen = plan.semanas().stream().flatMap(s -> s.sesiones().stream()).toList();
        assertEquals("running-plan", archivo.formato());
        assertEquals(1, archivo.version());
        assertEquals(7, archivo.cicloId());
        assertEquals(5, archivo.zonas().size());
        assertEquals(origen.size(), archivo.sesiones().size());
        for (int i = 0; i < origen.size(); i++) {
            SesionGenerada o = origen.get(i);
            SesionPlan s = archivo.sesiones().get(i);
            assertEquals(o.id(), s.id());
            assertEquals(o.dia().fecha().toString(), s.fecha());
            assertEquals(o.salida().tipo().name(), s.tipo());
            assertEquals(o.salida().minutos(), s.minutos(), 1e-9);
            assertEquals(o.salida().bloques().size(), s.bloques().size());
            for (int b = 0; b < s.bloques().size(); b++) {
                assertEquals(o.salida().bloques().get(b).zona(), s.bloques().get(b).zona());
                assertEquals(o.salida().bloques().get(b).repeticiones(), s.bloques().get(b).repeticiones());
                assertEquals(o.salida().bloques().get(b).minutos(), s.bloques().get(b).minutos());
            }
        }
        SemanaPlan primera = plan.semanas().get(0);
        assertEquals(primera.semana().numero(), archivo.sesiones().get(0).semana());
        assertEquals(primera.semana().fase().name(), archivo.sesiones().get(0).fase());
    }

    @Test
    void carreraEnElArchivo() {
        PlanArchivo archivo = ArmadorPlan.armar(7, generar(), Zonas.desdeFcu(170));

        SesionPlan ultima = archivo.sesiones().get(archivo.sesiones().size() - 1);
        assertEquals("CARRERA", ultima.tipo());
        assertEquals(HOY.plusWeeks(9).plusDays(6).toString(), ultima.fecha());
        assertTrue(ultima.bloques().isEmpty());
    }
}
