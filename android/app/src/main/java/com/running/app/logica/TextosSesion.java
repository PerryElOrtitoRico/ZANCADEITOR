package com.running.app.logica;

import com.running.registro.BloquePlan;
import com.running.registro.NombresTipo;
import com.running.registro.PlanArchivo;
import com.running.registro.SesionPlan;
import com.running.registro.SemanaArchivo;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/** Textos de las pantallas Sesión y Planes: todo lo que se arma a partir de datos del plan y del registro. */
public final class TextosSesion {

    private static final String[] DIAS = {"lun", "mar", "mié", "jue", "vie", "sáb", "dom"};

    private TextosSesion() {
    }

    /**
     * Un bloque en una línea, igual que en la PC: {@code 5' a 7:18–7:51}, {@code 1,6 km a 6:44–7:29} o
     * {@code 6 × (1' a 5:02–5:21 / 2' a 7:18–7:51)}.
     */
    public static String bloque(BloquePlan b) {
        String trabajo = (b.minutos() != null ? minutos(b.minutos()) : numero(b.km()) + " km") + " a "
                + rango(b.ritmoMinSegKm(), b.ritmoMaxSegKm());
        if (b.minutosPausa() == null || b.minutosPausa() <= 0) {
            return b.repeticiones() > 1 ? b.repeticiones() + " × " + trabajo : trabajo;
        }
        String descanso = minutos(b.minutosPausa()) + (b.pausaRitmoMinSegKm() != null
                ? " a " + rango(b.pausaRitmoMinSegKm(), b.pausaRitmoMaxSegKm()) : "");
        return (b.repeticiones() > 1 ? b.repeticiones() + " × " : "") + "(" + trabajo + " / " + descanso + ")";
    }

    /** "5K · desde 30/11/2026" (sin el "desde" si el plan no tiene semanas). */
    public static String nombrePlan(PlanArchivo plan) {
        String primera = Sesiones.primeraFecha(plan);
        if (primera.isEmpty()) return plan.titulo();
        return plan.titulo() + " · desde " + primera.substring(8, 10) + "/" + primera.substring(5, 7) + "/" + primera.substring(0, 4);
    }

    /** "Semana 3 · Día 2 · Rodaje base 5 · 40 min"; la carrera, "Carrera · mar 26/01". */
    public static String titulo(SesionPlan s) {
        if (s.fecha() != null) return "Carrera · " + diaYFecha(s.fecha());
        return "Semana " + s.semana() + " · " + lineaDia(s) + " · " + Math.round(s.minutos()) + " min";
    }

    /** "Día 2 · Rodaje base 5", para elegir el día de la semana; la carrera, "Carrera · mar 26/01". */
    public static String lineaDia(SesionPlan s) {
        if (s.fecha() != null) return "Carrera · " + diaYFecha(s.fecha());
        return "Día " + s.dia() + " · " + tipo(s.tipo()) + " " + s.nivel();
    }

    /** "Pico · 5,8 km · 40 min"; solo la fase en la carrera. */
    public static String faseYDuracion(PlanArchivo plan, SesionPlan s) {
        String fase = "";
        for (SemanaArchivo x : plan.semanas()) if (x.numero() == s.semana()) fase = capitalizar(x.fase());
        if (s.fecha() != null || s.minutos() <= 0) return fase;
        return fase + " · " + String.format(Locale.ROOT, "%.1f", s.km()).replace('.', ',') + " km · "
                + Math.round(s.minutos()) + " min";
    }

    /** "SERIES_CORTAS" → "Series cortas", "FUNDACION" → "Fundación" (igual que en la PC). */
    public static String tipo(String nombre) {
        return NombresTipo.de(nombre);
    }

    /** "2026-10-30" → "vie 30/10". */
    public static String diaYFecha(String iso) {
        LocalDate f = LocalDate.parse(iso);
        return DIAS[f.getDayOfWeek().getValue() - 1] + " " + fechaCorta(iso);
    }

    /** Los 10 primeros caracteres de una fecha ISO (con o sin hora) como "dd/MM". */
    public static String fechaCorta(String iso) {
        if (iso == null || iso.length() < 10) return iso == null ? "" : iso;
        return iso.substring(8, 10) + "/" + iso.substring(5, 7);
    }

    /** "30:07" o, desde la hora, "1:05:00". */
    public static String tiempo(int segundos) {
        int h = segundos / 3600;
        int m = segundos % 3600 / 60;
        int s = segundos % 60;
        return h > 0 ? String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s) : String.format(Locale.ROOT, "%d:%02d", m, s);
    }

    /** "3,93 km" (coma decimal). */
    public static String km(int metros) {
        return String.format(Locale.ROOT, "%.2f", metros / 1000.0).replace('.', ',') + " km";
    }

    /** Ritmo medio "7:39 /km"; "—" si no hay distancia. */
    public static String ritmo(int segundos, int metros) {
        if (metros <= 0) return "—";
        return minSeg((int) Math.round(segundos * 1000.0 / metros)) + " /km";
    }

    private static String rango(int min, int max) {
        return min == max ? minSeg(min) : minSeg(min) + "–" + minSeg(max);
    }

    /** Minutos como {@code 5'} o {@code 1'30"}. */
    private static String minutos(double m) {
        long segundos = Math.round(m * 60);
        return segundos % 60 == 0 ? segundos / 60 + "'" : segundos / 60 + "'" + String.format(Locale.ROOT, "%02d", segundos % 60) + "\"";
    }

    private static String minSeg(int segKm) {
        return String.format(Locale.ROOT, "%d:%02d", segKm / 60, segKm % 60);
    }

    /** Sin ceros de más y con coma, con un decimal como mucho (igual que la PC): 1.0 → "1", 1.5 → "1,5". */
    private static String numero(double v) {
        return (v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.1f", v)).replace('.', ',');
    }

    private static String capitalizar(String enMayusculas) {
        if (enMayusculas == null || enMayusculas.isEmpty()) return "";
        String t = enMayusculas.replace('_', ' ').toLowerCase(Locale.ROOT);
        return Character.toUpperCase(t.charAt(0)) + t.substring(1);
    }
}
