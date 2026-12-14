package com.running.service.calculo;

import com.running.model.Fase;
import com.running.model.TipoSemana;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;

/** Volumen escalonado por semana: reparte subidas y descargas y calcula los km de cada una. Lógica pura. */
public final class Escalon {

    /** Estado previo al primer día del plan: subidas seguidas y km de la semana anterior. */
    public record CuentaInicial(int subidasSeguidas, double kmSemanaAnterior) {
        public static final CuentaInicial NINGUNA = new CuentaInicial(0, 0);
    }

    private static final double TOPE_SUBIDA = 1.10;

    private Escalon() {}

    /** Tipo de cada semana: la cuenta de subidas no se corta entre fases; el taper la reinicia. */
    public static List<TipoSemana> tipos(List<Semana> semanas, int semanasSubida, int subidasPrevias) {
        List<TipoSemana> r = new ArrayList<>();
        int cuenta = subidasPrevias;
        for (Semana s : semanas) {
            if (s.fase() == Fase.TAPER) {
                r.add(TipoSemana.TAPER);
                cuenta = 0;
            } else if (cuenta == semanasSubida) {
                r.add(TipoSemana.DESCARGA);
                cuenta = 0;
            } else {
                r.add(TipoSemana.SUBIDA);
                cuenta++;
            }
        }
        return r;
    }

    /**
     * Km de cada semana según su tipo; en BASE las subidas crecen del arranque al techo con tope de 10 %. En el PICO van
     * al techo sin pasar el 10 % sobre la subida anterior (o, si el plan arranca en el PICO, sobre la semana anterior al
     * plan; sin historia arranca al 85 % del techo, como la BASE).
     */
    public static double[] volumenes(List<Semana> semanas, List<TipoSemana> tipos, ToDoubleFunction<Fase> techo,
                                     ReglaEscalon e, double kmSemanaAnterior) {
        int n = semanas.size();
        double[] km = new double[n];
        double subidaAnterior = -1;
        int i = 0;
        while (i < n) {
            Fase fase = semanas.get(i).fase();
            int fin = i;
            while (fin < n && semanas.get(fin).fase() == fase) fin++;
            int k = 0;
            for (int x = i; x < fin; x++) if (tipos.get(x) == TipoSemana.SUBIDA) k++;
            int j = 0;
            double pPrev = 0;
            for (int x = i; x < fin; x++) {
                if (tipos.get(x) == TipoSemana.SUBIDA) {
                    double p = 1;
                    if (fase == Fase.BASE) {
                        p = k == 1 ? 1 : e.arranque() + (1 - e.arranque()) * j / (k - 1);
                        if (j > 0) p = Math.min(p, TOPE_SUBIDA * pPrev);
                        pPrev = p;
                    }
                    km[x] = p * techo.applyAsDouble(fase);
                    if (fase == Fase.PICO) {
                        if (subidaAnterior < 0 && kmSemanaAnterior <= 0) km[x] *= e.arranque();
                        else km[x] = Math.min(km[x], TOPE_SUBIDA
                                * (subidaAnterior >= 0 ? subidaAnterior : kmSemanaAnterior));
                    }
                    subidaAnterior = km[x];
                    j++;
                } else if (tipos.get(x) == TipoSemana.TAPER) {
                    km[x] = techo.applyAsDouble(Fase.TAPER);
                }
            }
            i = fin;
        }
        for (int x = 0; x < n; x++) {
            if (tipos.get(x) != TipoSemana.DESCARGA) continue;
            if (x > 0) km[x] = e.descarga() * km[x - 1];
            else if (kmSemanaAnterior > 0) km[x] = e.descarga() * kmSemanaAnterior;
            else km[x] = e.descarga() * e.arranque() * techo.applyAsDouble(semanas.get(0).fase());
        }
        return km;
    }

    /**
     * Ajuste semanal: corre una subida del tramo (cada subida desde {@code desde} repite la anterior). Una descarga del
     * tramo cuya semana anterior cambió baja en la misma proporción; las demás fases no se tocan.
     */
    public static double[] correr(List<Semana> semanas, List<TipoSemana> tipos, double[] km, int desde) {
        double[] r = km.clone();
        if (tipos.get(desde) != TipoSemana.SUBIDA) return r;
        Fase fase = semanas.get(desde).fase();
        int ini = desde;
        while (ini > 0 && semanas.get(ini - 1).fase() == fase) ini--;
        List<Integer> subidas = new ArrayList<>();
        for (int x = ini; x < semanas.size() && semanas.get(x).fase() == fase; x++) {
            if (tipos.get(x) == TipoSemana.SUBIDA) subidas.add(x);
        }
        int m = subidas.indexOf(desde);
        if (m == 0) return r;
        for (int j = m; j < subidas.size(); j++) r[subidas.get(j)] = km[subidas.get(j - 1)];
        for (int x = desde + 1; x < r.length && semanas.get(x).fase() == fase; x++) {
            if (tipos.get(x) == TipoSemana.DESCARGA && r[x - 1] != km[x - 1] && km[x - 1] > 0) {
                r[x] = km[x] * r[x - 1] / km[x - 1];
            }
        }
        return r;
    }
}
