package com.running.service.calculo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import com.running.model.Bloque;
import com.running.model.Distancia;
import com.running.model.Fase;
import com.running.model.TipoSalida;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class TablasTest {

    @Test
    void originales_cargaLaTablaCompleta() {
        Tablas t = Tablas.originales();

        assertEquals(4, t.planes().size());
        assertEquals(0.4, t.factorDias().get(2), 1e-9);
        assertEquals(List.of(0, 2, 5), t.descansos().get(4));
        for (TipoSalida tipo : TipoSalida.values()) {
            if (tipo == TipoSalida.CARRERA) continue;
            List<NivelSalida> niveles = t.menu().get(tipo);
            assertNotNull(niveles, "falta el tipo " + tipo);
            assertFalse(niveles.isEmpty(), "sin niveles: " + tipo);
        }
        assertEquals(1.0, Arrays.stream(t.repartoDias()).sum(), 0.001);
    }

    @Test
    void originales_planesYCalidad() {
        Tablas t = Tablas.originales();

        assertEquals(new NivelPlan(6, 8, 1, 189, 296, 1, 7), t.planes().get(Distancia.MEDIA).niveles().get(1));
        assertEquals(new NivelPlan(6, 7, 2, 284, 380, 2, 8), t.planes().get(Distancia.MEDIA).niveles().get(2));
        assertEquals(new NivelPlan(9, 7, 2, 403, 651, 5, 15), t.planes().get(Distancia.MARATON).niveles().get(3));
        assertEquals(new Rango(0.86, 0.92), t.balance().get(Fase.BASE));
        // una regla de calidad por fase y distancia
        assertEquals(Fase.values().length * Distancia.values().length, t.calidad().size());
        assertEquals(12, t.calidad().stream().map(r -> r.fase() + "/" + r.distancia()).distinct().count());
    }

    @Test
    void originales_menuConLosNivelesDelLibro() {
        Tablas t = Tablas.originales();

        assertEquals(9, t.menu().get(TipoSalida.RECUPERACION).size());
        assertEquals(15, t.menu().get(TipoSalida.LARGA).size());
        assertEquals(14, t.menu().get(TipoSalida.FARTLEK).size());
        assertEquals(4, t.menu().get(TipoSalida.SERIES_MIXTAS).size());
        // larga 1: 6 millas = 1 mi Z1 + 4,5 mi Z2 + 0,5 mi Z1, en km redondeados a 0,1
        List<Bloque> larga1 = t.menu().get(TipoSalida.LARGA).get(0).bloques();
        assertEquals(List.of(new Bloque(1, null, 1.6, 1, null, null),
                new Bloque(2, null, 7.2, 1, null, null),
                new Bloque(1, null, 0.8, 1, null, null)), larga1);
        // series largas 3: 3 x (5' Z4 / 3' Z1)
        assertEquals(new Bloque(4, 5.0, null, 3, 1, 3.0),
                t.menu().get(TipoSalida.SERIES_LARGAS).get(2).bloques().get(2));
    }

    @Test
    void gson_idaYVuelta() {
        Tablas original = Tablas.originales();
        Gson gson = new Gson();

        Tablas leida = gson.fromJson(gson.toJson(original), Tablas.class);

        assertEquals(original, leida);
        assertTrue(leida.menu().get(TipoSalida.TEMPO).size() > 0);
    }
}
