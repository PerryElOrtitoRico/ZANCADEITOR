package com.running.ui;

import com.running.service.analisis.AnalisisPlan;
import com.running.service.analisis.ProgresoCiclo;
import com.running.service.calculo.Textos;
import java.util.Locale;

/** Textos de las pantallas de avance que se arman a partir del análisis. */
final class TextosProgreso {

    private TextosProgreso() {}

    /** El cumplimiento contra lo planeado hasta hoy; «—» si todavía no había nada planeado. */
    static String cumplimientoHastaHoy(ProgresoCiclo.Totales t) {
        return t.kmPlanillaHastaHoy() > 0 ? Textos.porcentaje(t.cumplimientoHastaHoy()) : "—";
    }

    /** «2 salidas · 40 min · 7,0 km»: lo hecho en fechas que no son de ninguna semana del plan. */
    static String fueraDelPlan(AnalisisPlan.FueraDelPlan f) {
        return f.salidas() + (f.salidas() == 1 ? " salida" : " salidas") + " · " + Textos.duracion(f.minutos())
                + " · " + String.format(Locale.ROOT, "%.1f km", f.km()).replace('.', ',');
    }

    /** La píldora de la barra: los registros que todavía no llegaron al Panel; null si no hay nada esperando. */
    static String avisoPanel(boolean activo, int pendientes) {
        if (!activo || pendientes <= 0) return null;
        return pendientes == 1 ? "1 envío esperando al Panel" : pendientes + " envíos esperando al Panel";
    }
}
