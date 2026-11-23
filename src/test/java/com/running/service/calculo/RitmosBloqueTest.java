package com.running.service.calculo;

import static com.running.model.PerfilVelocidad.ENDURANCE_MONSTER;
import static com.running.model.PerfilVelocidad.SPEEDSTER;
import static com.running.model.TipoSalida.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.running.model.RangoRitmo;
import com.running.model.RitmosMcMillan;
import com.running.service.ritmos.RitmosPrueba;
import org.junit.jupiter.api.Test;

class RitmosBloqueTest {

    private final Tablas t = Tablas.originales();
    private final RitmosMcMillan r = RitmosPrueba.ejemplo();

    @Test
    void z4EsUnion1000y1200Speedster() {
        assertEquals(new RangoRitmo(323, 338), RitmosBloque.rango(4, SERIES_LARGAS, r, SPEEDSTER, t));
    }

    @Test
    void z5Es400DelPerfil() {
        assertEquals(new RangoRitmo(302, 321), RitmosBloque.rango(5, SERIES_CORTAS, r, SPEEDSTER, t));
        assertEquals(new RangoRitmo(309, 328), RitmosBloque.rango(5, SERIES_CORTAS, r, ENDURANCE_MONSTER, t));
    }

    @Test
    void z2EnLargaEsLong() {
        assertEquals(new RangoRitmo(404, 449), RitmosBloque.rango(2, LARGA, r, SPEEDSTER, t));
        assertEquals(new RangoRitmo(403, 431), RitmosBloque.rango(2, FUNDACION, r, SPEEDSTER, t));
    }

    @Test
    void z3EnCruceroEsCruise() {
        assertEquals(new RangoRitmo(352, 362), RitmosBloque.rango(3, CRUCERO, r, SPEEDSTER, t));
        assertEquals(new RangoRitmo(362, 374), RitmosBloque.rango(3, TEMPO, r, SPEEDSTER, t));
    }
}
