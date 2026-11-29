package com.running.registro;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Cada vuelta de 1 km de una salida contra lo que pedía la sesión del plan. Lógica pura compartida por el celular y la
 * PC (paquete {@code registro}: nada de Java nuevo, corre en Android minSdk 26).
 */
public final class VueltasContraPlan {

    private VueltasContraPlan() {}

    /**
     * Una línea por vuelta con metros &gt; 0, numerada con su lugar en {@code detalle.vueltas()}:
     * {@code "1. 1,00 km · 6:12/km · Z2 · pedido"}. Lista vacía si no hay vueltas.
     *
     * @param sesion la sesión del plan; null si la salida es extra (entonces no se agrega «pedido»/«no pedido»)
     * @param zonas  las zonas del plan; puede ser null o vacía
     */
    public static List<String> lineas(DetalleTcx detalle, SesionPlan sesion, List<ZonaPlan> zonas) {
        List<String> res = new ArrayList<>();
        if (detalle == null) return res;

        for (int i = 0; i < detalle.vueltas().size(); i++) {
            VueltaTcx v = detalle.vueltas().get(i);
            if (v.metros() <= 0) continue;
            int ritmo = (int) Math.round(v.segundos() * 1000.0 / v.metros());
            StringBuilder t = new StringBuilder();
            t.append(i + 1).append(". ").append(String.format(Locale.forLanguageTag("es-AR"), "%.2f", v.metros() / 1000.0)).append(" km · ").append(ritmo / 60).append(":").append(String.format("%02d", ritmo % 60)).append("/km · ");
            Integer zona = zonaDe(ritmo, sesion, zonas);
            if (zona == null) t.append("fuera de los ritmos");
            else { t.append("Z").append(zona); if (sesion != null) t.append(pedida(zona, sesion) ? " · pedido" : " · no pedido"); }
            res.add(t.toString());
        }
        return res;
    }

    /**
     * Número de zona de un ritmo (s/km), o null si no cae en ninguna.
     * La zona con {@code ritmoSegKm} no nulo más cercano; empate: la de número menor. Si ninguna zona tiene
     * {@code ritmoSegKm}: la zona del primer bloque de la sesión cuyo rango [ritmoMinSegKm, ritmoMaxSegKm] contiene el
     * ritmo; si no hay sesión o ninguno lo contiene, null.
     */
    static Integer zonaDe(int ritmoSegKm, SesionPlan sesion, List<ZonaPlan> zonas) {
        Integer mejor = null;
        int mejorDistancia = Integer.MAX_VALUE;

        if (zonas != null) {
            for (ZonaPlan z : zonas) {
                if (z.ritmoSegKm() == null) continue;
                int dist = Math.abs(z.ritmoSegKm() - ritmoSegKm);
                if (dist < mejorDistancia || (dist == mejorDistancia && z.numero() < mejor)) {
                    mejor = z.numero();
                    mejorDistancia = dist;
                }
            }
        }

        if (mejor != null) return mejor;

        if (sesion == null) return null;

        for (BloquePlan b : sesion.bloques()) {
            if (ritmoSegKm >= b.ritmoMinSegKm() && ritmoSegKm <= b.ritmoMaxSegKm()) return b.zona();
        }

        return null;
    }

    /**
     * Las zonas del plan con su ritmo de referencia. Si las zonas ya traen {@code ritmoSegKm}, son esas; si no (el plan
     * de la PC las manda sin ritmo), el ritmo de cada zona es el promedio del centro de los rangos de todos los bloques
     * (y pausas) del plan que la usan. Así cada vuelta cae en la zona más cercana aunque la sesión no la pida.
     */
    public static List<ZonaPlan> zonasConRitmo(PlanArchivo plan) {
        if (plan == null) return new ArrayList<>();
        for (ZonaPlan z : plan.zonasFc()) {
            if (z.ritmoSegKm() != null) return plan.zonasFc();
        }
        java.util.TreeMap<Integer, double[]> suma = new java.util.TreeMap<>();
        for (SesionPlan s : plan.sesiones()) {
            if (s.bloques() == null) continue;
            for (BloquePlan b : s.bloques()) {
                sumar(suma, b.zona(), b.ritmoMinSegKm(), b.ritmoMaxSegKm());
                if (b.zonaPausa() != null && b.pausaRitmoMinSegKm() != null && b.pausaRitmoMaxSegKm() != null) {
                    sumar(suma, b.zonaPausa(), b.pausaRitmoMinSegKm(), b.pausaRitmoMaxSegKm());
                }
            }
        }
        List<ZonaPlan> res = new ArrayList<>();
        for (java.util.Map.Entry<Integer, double[]> e : suma.entrySet()) {
            res.add(new ZonaPlan(e.getKey(), "Z" + e.getKey(), 0, null, (int) Math.round(e.getValue()[0] / e.getValue()[1])));
        }
        return res;
    }

    private static void sumar(java.util.Map<Integer, double[]> suma, int zona, int min, int max) {
        if (min <= 0 || max <= 0) return;
        double[] s = suma.computeIfAbsent(zona, k -> new double[2]);
        s[0] += (min + max) / 2.0;
        s[1]++;
    }

    /** true si algún bloque de la sesión tiene esa zona como {@code zona()} o como {@code zonaPausa()}. */
    static boolean pedida(int zona, SesionPlan sesion) {
        if (sesion == null) return false;
        for (BloquePlan b : sesion.bloques()) {
            if (b.zona() == zona || (b.zonaPausa() != null && b.zonaPausa() == zona)) return true;
        }
        return false;
    }
}
