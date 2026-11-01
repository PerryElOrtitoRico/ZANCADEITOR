package com.running.service.calculo;

import com.running.model.Fase;
import com.running.model.Parametros;
import java.util.List;

/** Carga semanal teórica del plan, en minutos. */
public final class CargaSemanal {

    private CargaSemanal() {}

    /**
     * Minutos teóricos de cada semana. En base y pico la carga sube linealmente de la inicial a la de pico
     * (con ×{@code factorRecuperacion} en las semanas de recuperación); en el taper es la de pico por el
     * factor de la tabla. Todo se multiplica por el factor de los días y se redondea al final.
     */
    public static int[] teoria(Parametros p, List<Semana> semanas, Tablas t) {
        NivelPlan nivel = t.planes().get(p.distancia()).niveles().get(p.nivel());
        Double factorDias = t.factorDias().get(p.dias());
        if (factorDias == null) {
            throw new IllegalArgumentException("No hay factor para " + p.dias() + " días");
        }
        int n = (int) semanas.stream().filter(s -> s.fase() != Fase.TAPER).count();
        int largoTaper = semanas.size() - n;
        double[] factoresTaper = largoTaper >= 2 ? t.taper2() : t.taper1();

        int[] carga = new int[semanas.size()];
        int posTaper = 0;
        for (int k = 0; k < semanas.size(); k++) {
            Semana s = semanas.get(k);
            double minutos;
            if (s.fase() == Fase.TAPER) {
                minutos = nivel.cargaPico() * factoresTaper[Math.min(posTaper++, factoresTaper.length - 1)];
            } else {
                double fraccion = n > 1 ? (double) k / (n - 1) : 0;
                minutos = nivel.cargaInicial() + (nivel.cargaPico() - nivel.cargaInicial()) * fraccion;
                if (s.recuperacion()) minutos *= t.factorRecuperacion();
            }
            carga[k] = (int) Math.round(minutos * factorDias);
        }
        return carga;
    }
}
