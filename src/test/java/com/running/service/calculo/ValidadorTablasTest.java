package com.running.service.calculo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import com.running.model.Bloque;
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
    void originalesValidas() {
        assertEquals(List.of(), ValidadorTablas.errores(Tablas.originales()));
    }

    @Test
    void factorDiasFueraDeRango() {
        Tablas t = copia();
        t.factorDias().put(5, 1.2);
        assertUnError(t, "factor de 5 días");
    }

    @Test
    void factorRecuperacionFueraDeRango() {
        Tablas t = new Tablas(copia().planes(), copia().factorDias(), copia().descansos(), copia().repartoDias(),
                -0.1, copia().taper1(), copia().taper2(), copia().balance(), copia().calidad(), copia().menu());
        assertUnError(t, "recuperación");
    }

    @Test
    void taperFueraDeRango() {
        Tablas t = copia();
        t.taper2()[1] = 1.5;
        assertUnError(t, "taper");
    }

    @Test
    void repartoNoSumaUno() {
        Tablas t = copia();
        t.repartoDias()[0] = 0.2;
        assertUnError(t, "reparto");
    }

    @Test
    void repartoTolera1Centesima() {
        Tablas t = copia();
        t.repartoDias()[0] += 0.009;
        assertEquals(List.of(), ValidadorTablas.errores(t));
    }

    @Test
    void repartoSinSieteDias() {
        Tablas t = new Tablas(copia().planes(), copia().factorDias(), copia().descansos(),
                new double[]{0.5, 0.5}, 0.8, copia().taper1(), copia().taper2(), copia().balance(), copia().calidad(),
                copia().menu());
        assertUnError(t, "reparto");
    }

    @Test
    void faltaUnDiaEnFactorDias() {
        Tablas t = copia();
        t.factorDias().remove(3);
        assertUnError(t, "factor de días");
    }

    @Test
    void faltaUnDiaEnDescansos() {
        Tablas t = copia();
        t.descansos().remove(4);
        assertUnError(t, "descansos");
    }

    @Test
    void descansosConDiaInexistente() {
        Tablas t = copia();
        t.descansos().put(6, new ArrayList<>(List.of(7)));
        assertUnError(t, "descansos");
    }

    @Test
    void descansosConCantidadIncorrecta() {
        Tablas t = copia();
        t.descansos().put(5, new ArrayList<>(List.of(2)));
        assertUnError(t, "descansos");
    }

    @Test
    void rangoConMinMayorQueMax() {
        Tablas t = copia();
        t.balance().put(Fase.BASE, new Rango(0.95, 0.86));
        assertUnError(t, "balance");
    }

    @Test
    void bloqueConMinutosYKm() {
        Tablas t = copia();
        List<Bloque> bloques = new ArrayList<>(t.menu().get(TipoSalida.FUNDACION).get(0).bloques());
        bloques.set(0, new Bloque(1, 20.0, 3.0, 1, null, null));
        t.menu().get(TipoSalida.FUNDACION).set(0, new NivelSalida(1, bloques));
        assertUnError(t, "minutos o km");
    }

    @Test
    void bloqueSinMinutosNiKm() {
        Tablas t = copia();
        List<Bloque> bloques = new ArrayList<>(t.menu().get(TipoSalida.FUNDACION).get(0).bloques());
        bloques.set(0, new Bloque(1, null, null, 1, null, null));
        t.menu().get(TipoSalida.FUNDACION).set(0, new NivelSalida(1, bloques));
        assertUnError(t, "minutos o km");
    }

    private static void ponerNivel(Tablas t, NivelPlan n) {
        t.planes().get(com.running.model.Distancia.K5).niveles().put(1, n);
    }

    @Test
    void repartoConNaN() {
        Tablas t = copia();
        t.repartoDias()[2] = Double.NaN;
        assertUnError(t, "fracción del reparto");
    }

    @Test
    void repartoConFraccionFueraDeRango() {
        Tablas t = copia();
        t.repartoDias()[0] = 1.13; // la suma se mantiene en 1
        t.repartoDias()[1] = -0.85;
        assertUnError(t, "fracción del reparto");
    }

    @Test
    void planConSemanasEnCero() {
        Tablas t = copia();
        ponerNivel(t, new NivelPlan(0, 5, 1, 130, 232));
        assertUnError(t, "mayores que 0");
    }

    @Test
    void planConTaperEnCero() {
        Tablas t = copia();
        ponerNivel(t, new NivelPlan(3, 5, 0, 130, 232));
        assertUnError(t, "mayores que 0");
    }

    @Test
    void planConMasDe24Semanas() {
        Tablas t = copia();
        ponerNivel(t, new NivelPlan(12, 10, 3, 130, 232));
        assertUnError(t, "máximo es 24");
    }

    @Test
    void planCon24SemanasEsValido() {
        Tablas t = copia();
        ponerNivel(t, new NivelPlan(12, 10, 2, 130, 232));
        assertEquals(List.of(), ValidadorTablas.errores(t));
    }

    @Test
    void planConCargaInicialMayorQueDePico() {
        Tablas t = copia();
        ponerNivel(t, new NivelPlan(3, 5, 1, 300, 232));
        assertUnError(t, "carga");
    }

    @Test
    void planConCargaNoPositiva() {
        Tablas t = copia();
        ponerNivel(t, new NivelPlan(3, 5, 1, 0, 232));
        assertUnError(t, "carga");
    }
}
