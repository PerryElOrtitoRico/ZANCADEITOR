package com.running.service.ritmos;

import com.running.model.PerfilVelocidad;
import com.running.model.RangoRitmo;
import com.running.model.RitmosMcMillan;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Revisa que los ritmos tengan sentido antes de guardarlos o generar con ellos. */
public final class ValidadorRitmos {

    static final int MINIMO_SEG_KM = 150; // 2:30
    static final int MAXIMO_SEG_KM = 720; // 12:00

    private static final String[][] NOMBRES = {
            {RitmosMcMillan.RECOVERY, "Recovery"}, {RitmosMcMillan.EASY, "Easy"}, {RitmosMcMillan.LONG, "Long"},
            {RitmosMcMillan.BAKKEN, "Bakken"}, {RitmosMcMillan.STEADY, "Steady-State"}, {RitmosMcMillan.TEMPO, "Tempo"},
            {RitmosMcMillan.TEMPO_INTERVALS, "Tempo Intervals"}, {RitmosMcMillan.CRUISE, "Cruise"},
            {RitmosMcMillan.THRESHOLD, "Threshold"}, {RitmosMcMillan.CV, "Critical Velocity"},
            {RitmosMcMillan.VO2MAX, "VO2 Max"}, {RitmosMcMillan.GOAL, "Goal"},
    };
    /** Pares {más lento, más rápido} que tienen que respetar el orden. */
    private static final String[][] ORDEN = {
            {RitmosMcMillan.RECOVERY, RitmosMcMillan.EASY}, {RitmosMcMillan.RECOVERY, RitmosMcMillan.LONG},
            {RitmosMcMillan.EASY, RitmosMcMillan.TEMPO}, {RitmosMcMillan.LONG, RitmosMcMillan.TEMPO},
            {RitmosMcMillan.TEMPO, RitmosMcMillan.CRUISE},
    };

    private ValidadorRitmos() {}

    public static List<String> errores(RitmosMcMillan r) {
        List<String> errores = new ArrayList<>();
        for (String[] n : NOMBRES) {
            RangoRitmo rango = r.entrenamiento().get(n[0]);
            if (rango != null) revisar(n[1], rango, errores);
        }
        for (PerfilVelocidad p : r.speed().keySet()) {
            r.speed().get(p).forEach((m, rango) -> revisar("Speed " + m + " m", rango, errores));
        }
        for (PerfilVelocidad p : r.sprint().keySet()) {
            r.sprint().get(p).forEach((m, rango) -> revisar("Sprint " + m + " m", rango, errores));
        }
        for (String[] o : ORDEN) {
            RangoRitmo lento = r.entrenamiento().get(o[0]);
            RangoRitmo rapido = r.entrenamiento().get(o[1]);
            if (lento != null && rapido != null && lento.medio() <= rapido.medio()) {
                errores.add(nombre(o[0]) + " tiene que ser más lento que " + nombre(o[1]) + ".");
            }
        }
        RangoRitmo cruise = r.entrenamiento().get(RitmosMcMillan.CRUISE);
        for (Map.Entry<PerfilVelocidad, Map<Integer, RangoRitmo>> e : r.speed().entrySet()) {
            RangoRitmo mil = e.getValue().get(1000);
            RangoRitmo cuatrocientos = e.getValue().get(400);
            String perfil = LectorMcMillan.nombre(e.getKey());
            if (cruise != null && mil != null && cruise.medio() <= mil.medio()) {
                errores.add("Cruise tiene que ser más lento que Speed 1000 m (" + perfil + ").");
            }
            if (mil != null && cuatrocientos != null && mil.medio() <= cuatrocientos.medio()) {
                errores.add("Speed 1000 m tiene que ser más lento que Speed 400 m (" + perfil + ").");
            }
        }
        return errores;
    }

    private static void revisar(String nombre, RangoRitmo r, List<String> errores) {
        if (r.minSegKm() > r.maxSegKm()) {
            errores.add(nombre + ": el primer ritmo del rango tiene que ser el más rápido.");
        }
        if (r.minSegKm() < MINIMO_SEG_KM || r.maxSegKm() > MAXIMO_SEG_KM) {
            errores.add(nombre + ": los ritmos tienen que estar entre 2:30 y 12:00 por km.");
        }
    }

    private static String nombre(String clave) {
        for (String[] n : NOMBRES) if (n[0].equals(clave)) return n[1];
        return clave;
    }
}
