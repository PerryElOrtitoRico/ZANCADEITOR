package com.running.service.calculo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import com.running.model.Distancia;
import com.running.model.Fase;
import com.running.model.TipoSalida;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ValidadorTablasTest {

    /** Copia independiente de las originales: cada test rompe una regla sin afectar a los demás. */
    private static Tablas copia() {
        Gson g = new Gson();
        return g.fromJson(g.toJson(Tablas.originales()), Tablas.class);
    }

    private static void assertUnError(Tablas t, String fragmento) {
        List<String> errores = ValidadorTablas.errores(t);
        assertEquals(1, errores.size(), "errores: " + errores);
        assertTrue(errores.get(0).contains(fragmento), errores.get(0));
    }

    @Test
    void originalesSonValidas() {
        assertEquals(List.of(), ValidadorTablas.errores(Tablas.originales()));
    }

    @Test
    void multiplicadorNegativoEsError() {
        Tablas t = copia();
        t.multiplicadores().get(Distancia.K5).put(2, new Multiplicadores(4.5, -1, 3.5));
        assertUnError(t, "multiplicador");
    }

    @Test
    void calidadConTipoSinMenuEsError() {
        Tablas t = copia();
        t.menu().remove(TipoSalida.CRUCERO);
        assertUnError(t, "CRUCERO");
    }

    @Test
    void zonaSinRitmoEsError() {
        Tablas t = copia();
        t.ritmoZona().removeIf(r -> r.zona() == 4);
        assertUnError(t, "zona 4");
    }

    @Test
    void fraccionesDeLargaInvertidasEsError() {
        Tablas t = copia();
        Tablas mala = new Tablas(t.multiplicadores(), new ReglaLarga(0.4, 0.3, t.larga().topeKm(),
                t.larga().topeMinutos(), t.larga().topeMinutosPocosDias()), t.balance(), t.calidad(),
                t.ritmoZona(), t.menu(), t.escalon());
        assertUnError(mala, "larga");
    }

    @Test
    void faltaCalidadDeUnaFaseEsError() {
        Tablas t = copia();
        List<CalidadFase> calidad = new ArrayList<>(t.calidad());
        calidad.removeIf(c -> c.fase() == Fase.TAPER && c.grupo() == Tablas.GrupoDistancia.LARGA);
        Tablas mala = new Tablas(t.multiplicadores(), t.larga(), t.balance(), calidad, t.ritmoZona(), t.menu(), t.escalon());
        assertUnError(mala, "TAPER");
    }

    private static Tablas conEscalon(Tablas t, ReglaEscalon e) {
        return new Tablas(t.multiplicadores(), t.larga(), t.balance(), t.calidad(), t.ritmoZona(), t.menu(), e);
    }

    @Test
    void escalonFueraDeRangoEsError() {
        Tablas t = copia();
        assertUnError(conEscalon(t, new ReglaEscalon(0, 0.8, 3)), "arranque");
        assertUnError(conEscalon(t, new ReglaEscalon(1.1, 0.8, 3)), "arranque");
        assertUnError(conEscalon(t, new ReglaEscalon(0.85, 1, 3)), "descarga");
        assertUnError(conEscalon(t, new ReglaEscalon(0.85, 0, 3)), "descarga");
        assertUnError(conEscalon(t, new ReglaEscalon(0.85, 0.8, 0)), "subida");
        assertUnError(conEscalon(t, new ReglaEscalon(0.85, 0.8, 7)), "subida");
    }
}
