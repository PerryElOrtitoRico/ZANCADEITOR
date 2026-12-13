package com.running.service.calculo;

import com.running.model.Bloque;
import com.running.model.Distancia;
import com.running.model.Fase;
import com.running.model.TipoSalida;
import java.util.List;
import java.util.Map;

/** Revisa unas tablas editadas antes de guardarlas; cada error es un mensaje listo para mostrar. */
public final class ValidadorTablas {

    private ValidadorTablas() {}

    public static List<String> errores(Tablas t) {
        List<String> errores = new java.util.ArrayList<>();
        multiplicadores(t, errores);
        larga(t, errores);
        escalon(t, errores);
        rangos(t, errores);
        calidad(t, errores);
        ritmoZona(t, errores);
        bloques(t, errores);
        return errores;
    }

    private static boolean entreCeroYUno(double v) {
        return v >= 0 && v <= 1;
    }

    private static void multiplicadores(Tablas t, List<String> errores) {
        for (Distancia d : Distancia.values()) {
            Map<Integer, Multiplicadores> porNivel = t.multiplicadores() == null ? null : t.multiplicadores().get(d);
            for (int nivel = 1; nivel <= 3; nivel++) {
                Multiplicadores m = porNivel == null ? null : porNivel.get(nivel);
                if (m == null) {
                    errores.add("Falta el multiplicador de " + d + " nivel " + nivel + ".");
                } else if (!(m.base() > 0 && m.pico() > 0 && m.taper() > 0)) {
                    errores.add("Cada multiplicador de " + d + " nivel " + nivel + " tiene que ser mayor que 0.");
                }
            }
        }
    }

    private static void larga(Tablas t, List<String> errores) {
        ReglaLarga l = t.larga();
        if (l == null || !(l.minFraccion() > 0 && l.minFraccion() <= l.maxFraccion() && l.maxFraccion() < 1)) {
            errores.add("La fracción de la larga tiene que estar entre 0 y 1, con el mínimo menor o igual que el máximo.");
        }
    }

    private static void escalon(Tablas t, List<String> errores) {
        ReglaEscalon e = t.escalon();
        if (e == null || !(e.arranque() > 0 && e.arranque() <= 1)) {
            errores.add("El arranque del escalón tiene que ser mayor que 0 y menor o igual que 1.");
        }
        if (e == null || !(e.descarga() > 0 && e.descarga() < 1)) {
            errores.add("La descarga del escalón tiene que ser mayor que 0 y menor que 1.");
        }
        if (e == null || e.semanasSubida() < 1 || e.semanasSubida() > 6) {
            errores.add("Las semanas de subida del escalón tienen que ser de 1 a 6.");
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

    private static void calidad(Tablas t, List<String> errores) {
        for (Fase f : Fase.values()) {
            for (Tablas.GrupoDistancia g : Tablas.GrupoDistancia.values()) {
                CalidadFase regla = t.calidad().stream().filter(c -> c.fase() == f && c.grupo() == g).findFirst()
                        .orElse(null);
                if (regla == null || regla.tipos().isEmpty()) {
                    errores.add("Falta la calidad de la fase " + f + " para el grupo " + g + ".");
                    continue;
                }
                for (TipoSalida tipo : regla.tipos()) {
                    if (!t.menu().containsKey(tipo)) {
                        errores.add("La calidad de " + f + " usa " + tipo + ", que no está en el menú.");
                    }
                }
            }
        }
    }

    private static void ritmoZona(Tablas t, List<String> errores) {
        for (int zona = 1; zona <= 5; zona++) {
            final int z = zona;
            if (t.ritmoZona().stream().noneMatch(r -> r.zona() == z && r.tipo() == null)) {
                errores.add("Falta el ritmo general de la zona " + zona + ".");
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
