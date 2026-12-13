package com.running.app.grabacion;

import com.running.registro.BloquePlan;
import com.running.registro.SesionPlan;
import java.util.ArrayList;
import java.util.List;

/**
 * Los bloques de una sesión del plan como pasos uno detrás de otro (cada repetición y su pausa; la última repetición sin
 * pausa). Avanza con el tiempo y la distancia en movimiento y dice qué toca al empezar cada paso, sin juzgar cómo vas.
 */
public final class GuiaSesion {

    /** Un paso: dura {@code segundos} o {@code metros} (el otro es null). {@code numero} cuenta solo los de trabajo. */
    public record Paso(boolean pausa, int numero, Double segundos, Double metros, Integer ritmoMin, Integer ritmoMax) {}

    private final List<Paso> pasos;
    private final int deTrabajo;
    private final boolean porBloques;
    private int actual = -1;
    private double segInicio;
    private double mInicio;
    private boolean completa;

    public GuiaSesion(SesionPlan sesion) {
        pasos = expandir(sesion);
        int n = 0;
        for (Paso p : pasos) if (!p.pausa()) n++;
        deTrabajo = n;
        // Las suaves (recuperación, fundación, larga) se miran por km; las de calidad con bloques, por paso
        porBloques = pasos.size() > 1 && !List.of("RECUPERACION", "FUNDACION", "LARGA").contains(sesion.tipo());
    }

    /** true si las vueltas se cortan en cada paso de la guía en vez de cada km. */
    public boolean porBloques() {
        return porBloques;
    }

    /** true si el paso en curso es una pausa (false antes de empezar o con la sesión completa). */
    public boolean enPausa() {
        return actual >= 0 && !completa && pasos.get(actual).pausa();
    }

    static List<Paso> expandir(SesionPlan sesion) {
        List<Paso> res = new ArrayList<>();
        if (sesion == null || sesion.bloques() == null) return res;
        int n = 0;
        for (BloquePlan b : sesion.bloques()) {
            int reps = Math.max(1, b.repeticiones());
            for (int i = 1; i <= reps; i++) {
                res.add(new Paso(false, ++n, b.minutos() == null ? null : b.minutos() * 60,
                        b.km() == null ? null : b.km() * 1000, b.ritmoMinSegKm(), b.ritmoMaxSegKm()));
                if (i < reps && b.minutosPausa() != null && b.minutosPausa() > 0) {
                    res.add(new Paso(true, n, b.minutosPausa() * 60, null, b.pausaRitmoMinSegKm(), b.pausaRitmoMaxSegKm()));
                }
            }
        }
        return res;
    }

    public List<Paso> pasos() {
        return pasos;
    }

    /** La frase al empezar un paso nuevo o al completar la sesión; null si no cambió nada. */
    public String avanzar(double segundos, double metros) {
        if (pasos.isEmpty() || completa) return null;
        if (actual < 0) {
            actual = 0;
            segInicio = segundos;
            mInicio = metros;
            return frase(pasos.get(0));
        }
        String dicha = null;
        while (!completa && falta(pasos.get(actual), segundos, metros) <= 0) {
            Paso p = pasos.get(actual);
            // El paso siguiente arranca donde terminó este, no donde llegó el punto (con un GPS lento no se corre todo)
            if (p.segundos() != null) segInicio += p.segundos();
            else segInicio = segundos;
            if (p.metros() != null) mInicio += p.metros();
            else mInicio = metros;
            if (actual + 1 >= pasos.size()) {
                completa = true;
                dicha = "Sesión completa";
            } else {
                actual++;
                dicha = frase(pasos.get(actual));
            }
        }
        return dicha;
    }

    public boolean completa() {
        return completa;
    }

    /** Para la pantalla: «Bloque 3/9 · 1 km a 4:50–5:00 · faltan 420 m»; null sin guía o antes de empezar. */
    public String estado(double segundos, double metros) {
        if (pasos.isEmpty() || actual < 0) return null;
        if (completa) return "Sesión completa";
        Paso p = pasos.get(actual);
        double f = falta(p, segundos, metros);
        String cuanto = p.metros() != null ? Frases.km(p.metros()).replace(",00 km", " km")
                : Frases.tiempo(p.segundos()) + " min";
        String faltan = p.metros() != null ? Math.round(Math.max(0, f)) + " m" : Frases.tiempo(Math.max(0, f));
        String titulo = p.pausa() ? "Pausa" : "Bloque " + p.numero() + "/" + deTrabajo;
        return titulo + " · " + cuanto + rango(p, ":") + " · faltan " + faltan;
    }

    /** Segundos o metros que le faltan al paso desde donde empezó. */
    private double falta(Paso p, double segundos, double metros) {
        return p.metros() != null ? p.metros() - (metros - mInicio) : p.segundos() - (segundos - segInicio);
    }

    private String frase(Paso p) {
        String cuanto = p.metros() != null ? Frases.distanciaDicha(p.metros()) : Frases.tiempoDicho(p.segundos());
        if (p.pausa()) return "Pausa: " + cuanto;
        return "Bloque " + p.numero() + " de " + deTrabajo + ": " + cuanto + rango(p, " ");
    }

    private static String rango(Paso p, String sep) {
        if (p.ritmoMin() == null) return "";
        boolean dicho = sep.equals(" ");
        String a = dicho ? Frases.ritmoDicho(p.ritmoMin()) : Frases.ritmo(p.ritmoMin());
        if (p.ritmoMax() == null || p.ritmoMax().equals(p.ritmoMin())) return " a " + a;
        String b = dicho ? Frases.ritmoDicho(p.ritmoMax()) : Frases.ritmo(p.ritmoMax());
        return dicho ? " a " + a + " a " + b : " a " + a + "–" + b;
    }
}
