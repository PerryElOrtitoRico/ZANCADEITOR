package com.running.app.logica;

import com.running.registro.BloquePlan;
import com.running.registro.NombresTipo;
import com.running.registro.PlanArchivo;
import com.running.registro.SesionPlan;
import com.running.registro.ZonaPlan;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/** Textos de las pantallas Sesión y Planes: todo lo que se arma a partir de datos del plan y del registro. */
public final class TextosSesion {

    private static final String[] DIAS = {"lun", "mar", "mié", "jue", "vie", "sáb", "dom"};

    private TextosSesion() {
    }

    /**
     * Un bloque en una línea, por ejemplo {@code 6 × 1' Z5 (180+ ppm) / 2' Z1}: repeticiones, duración o distancia, zona
     * con su frecuencia cardíaca (y su ritmo, si lo tiene) y la pausa entre repeticiones.
     */
    public static String bloque(BloquePlan b, List<ZonaPlan> zonas) {
        StringBuilder s = new StringBuilder();
        if (b.repeticiones() > 1) s.append(b.repeticiones()).append(" × ");
        s.append(b.minutos() != null ? numero(b.minutos()) + "'" : b.km() != null ? numero(b.km()) + " km" : "?");
        s.append(" Z").append(b.zona());
        ZonaPlan z = zona(zonas, b.zona());
        if (z != null) {
            String fc = z.fcMax() == null ? z.fcMin() + "+ ppm" : z.fcMin() + "-" + z.fcMax() + " ppm";
            s.append(" (").append(fc);
            if (z.ritmoSegKm() != null) s.append(", ").append(minSeg(z.ritmoSegKm())).append(" /km");
            s.append(")");
        }
        if (b.minutosPausa() != null) {
            s.append(" / ").append(numero(b.minutosPausa())).append("'");
            if (b.zonaPausa() != null) s.append(" Z").append(b.zonaPausa());
        }
        return s.toString();
    }

    /** "Media maratón 2026 · desde 30/10/2026" (sin el "desde" si el plan no tiene sesiones). */
    public static String nombrePlan(PlanArchivo plan) {
        String primera = Sesiones.primeraFecha(plan);
        if (primera.isEmpty()) return plan.titulo();
        return plan.titulo() + " · desde " + primera.substring(8, 10) + "/" + primera.substring(5, 7) + "/" + primera.substring(0, 4);
    }

    /** "Semana 3 · Series cortas". */
    public static String titulo(SesionPlan s) {
        return "Semana " + s.semana() + " · " + tipo(s.tipo());
    }

    /** "vie 30/10 · Series cortas", para elegir el día de la semana. */
    public static String lineaDia(SesionPlan s) {
        return diaYFecha(s.fecha()) + " · " + tipo(s.tipo());
    }

    /** "Base · 50 min"; sin la duración si la sesión no tiene (la carrera). */
    public static String faseYDuracion(SesionPlan s) {
        String fase = capitalizar(s.fase());
        return s.minutos() > 0 ? fase + " · " + Math.round(s.minutos()) + " min" : fase;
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

    private static ZonaPlan zona(List<ZonaPlan> zonas, int numero) {
        for (ZonaPlan z : zonas) {
            if (z.numero() == numero) return z;
        }
        return null;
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
