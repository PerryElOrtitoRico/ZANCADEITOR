package com.running.service.calculo;

import com.running.model.Bloque;
import com.running.model.Distancia;
import com.running.model.Fase;
import com.running.model.TipoSalida;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Revisa que unas {@link Tablas} editadas tengan valores coherentes antes de guardarlas. */
public final class ValidadorTablas {

    private static final double TOLERANCIA_REPARTO = 0.01;
    private static final int SEMANAS_MAXIMAS = 24;

    private ValidadorTablas() {}

    /** Los problemas encontrados, en español y listos para mostrar; vacía si las tablas son válidas. */
    public static List<String> errores(Tablas t) {
        List<String> errores = new ArrayList<>();
        factores(t, errores);
        reparto(t, errores);
        planes(t, errores);
        dias(t, errores);
        rangos(t, errores);
        bloques(t, errores);
        return errores;
    }

    private static boolean entreCeroYUno(double v) {
        return v >= 0 && v <= 1;
    }

    private static void factores(Tablas t, List<String> errores) {
        for (Map.Entry<Integer, Double> e : t.factorDias().entrySet()) {
            if (e.getValue() == null || !entreCeroYUno(e.getValue())) {
                errores.add("El factor de " + e.getKey() + " días tiene que estar entre 0 y 1.");
            }
        }
        if (!entreCeroYUno(t.factorRecuperacion())) {
            errores.add("El factor de la semana de recuperación tiene que estar entre 0 y 1.");
        }
        revisarTaper(t.taper1(), "1 semana", errores);
        revisarTaper(t.taper2(), "2 semanas", errores);
    }

    private static void revisarTaper(double[] factores, String nombre, List<String> errores) {
        for (double f : factores) {
            if (!entreCeroYUno(f)) {
                errores.add("Los factores del taper de " + nombre + " tienen que estar entre 0 y 1.");
                return;
            }
        }
    }

    private static void reparto(Tablas t, List<String> errores) {
        double[] r = t.repartoDias();
        if (r.length != 7) {
            errores.add("El reparto de la carga tiene que tener los 7 días de la semana.");
            return;
        }
        for (double v : r) {
            if (!entreCeroYUno(v)) { // también rechaza NaN
                errores.add("Cada fracción del reparto de la carga tiene que estar entre 0 y 1.");
                return;
            }
        }
        double suma = 0;
        for (double v : r) suma += v;
        if (Math.abs(suma - 1) > TOLERANCIA_REPARTO) {
            errores.add("El reparto de la carga suma " + Math.round(suma * 1000) / 10.0 + " %: tiene que sumar 100 %.");
        }
    }

    private static void planes(Tablas t, List<String> errores) {
        for (Map.Entry<Distancia, TablaPlan> d : t.planes().entrySet()) {
            for (Map.Entry<Integer, NivelPlan> e : d.getValue().niveles().entrySet()) {
                NivelPlan n = e.getValue();
                String nombre = "el nivel " + e.getKey() + " de " + d.getKey();
                if (n.base() < 1 || n.pico() < 1 || n.taper() < 1) {
                    errores.add("Las semanas de base, pico y taper de " + nombre + " tienen que ser mayores que 0.");
                } else if (n.base() + n.pico() + n.taper() > SEMANAS_MAXIMAS) {
                    errores.add("Las semanas de " + nombre + " suman " + (n.base() + n.pico() + n.taper())
                            + ": el máximo es " + SEMANAS_MAXIMAS + ".");
                }
                if (n.cargaInicial() <= 0 || n.cargaPico() <= 0 || n.cargaInicial() > n.cargaPico()) {
                    errores.add("La carga de " + nombre
                            + " tiene que ser positiva, con la inicial menor o igual que la de pico.");
                }
                List<NivelSalida> largas = t.menu().get(TipoSalida.LARGA);
                int nivelesLarga = largas == null ? 0 : largas.size();
                boolean sinLarga = n.largaInicial() == 0 && n.largaMaxima() == 0;
                boolean conLarga = n.largaInicial() >= 1 && n.largaInicial() <= n.largaMaxima()
                        && n.largaMaxima() <= nivelesLarga;
                if (!sinLarga && !conLarga) {
                    errores.add("La larga de " + nombre + " tiene que ir de un nivel inicial a uno máximo entre 1 y "
                            + nivelesLarga + " (o los dos en 0 para no usar larga propia).");
                }
            }
        }
    }

    private static void dias(Tablas t, List<String> errores) {
        for (int d = 2; d <= 7; d++) {
            if (!t.factorDias().containsKey(d)) {
                errores.add("Falta el factor de días para " + d + " días por semana.");
            }
            List<Integer> descansos = t.descansos().get(d);
            if (descansos == null) {
                errores.add("Faltan los descansos para " + d + " días por semana.");
                continue;
            }
            Set<Integer> distintos = new HashSet<>(descansos);
            boolean fueraDeSemana = distintos.stream().anyMatch(x -> x == null || x < 0 || x > 6);
            if (fueraDeSemana || distintos.size() != descansos.size() || descansos.size() != 7 - d) {
                errores.add("Los descansos de " + d + " días por semana tienen que ser " + (7 - d)
                        + " días distintos entre 0 (lunes) y 6 (domingo).");
            }
        }
    }

    private static void rangos(Tablas t, List<String> errores) {
        for (Fase f : Fase.values()) {
            Rango r = t.balance().get(f);
            if (r == null) {
                errores.add("Falta el rango de balance de la fase " + f + ".");
            } else if (!entreCeroYUno(r.min()) || !entreCeroYUno(r.max()) || r.min() > r.max()) {
                errores.add("El rango de balance de la fase " + f
                        + " tiene que estar entre 0 y 1, con el mínimo menor o igual que el máximo.");
            }
        }
    }

    private static void bloques(Tablas t, List<String> errores) {
        for (Map.Entry<TipoSalida, List<NivelSalida>> e : t.menu().entrySet()) {
            for (NivelSalida n : e.getValue()) {
                for (int i = 0; i < n.bloques().size(); i++) {
                    Bloque b = n.bloques().get(i);
                    if ((b.minutos() == null) == (b.km() == null)) {
                        errores.add("El bloque " + (i + 1) + " del nivel " + n.nivel() + " de " + e.getKey()
                                + " tiene que tener minutos o km, no los dos ni ninguno.");
                    }
                }
            }
        }
    }
}
