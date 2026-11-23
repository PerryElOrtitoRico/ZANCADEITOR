package com.running.service.calculo;

import com.running.model.Bloque;
import com.running.model.RangoRitmo;
import com.running.model.Salida;
import com.running.model.Distancia;
import com.running.model.Fase;
import com.running.model.TipoSalida;
import com.running.registro.NombresTipo;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Nombres y formatos para mostrar el plan (en la pantalla y en el PDF). */
public final class Textos {

    private Textos() {}

    public static String nombre(TipoSalida tipo) {
        return NombresTipo.de(tipo.name());
    }

    public static String nombre(Distancia d) {
        return switch (d) {
            case K5 -> "5K";
            case K10 -> "10K";
            case MEDIA -> "Media maratón";
            case MARATON -> "Maratón";
        };
    }

    public static String nombre(Fase fase) {
        return switch (fase) {
            case BASE -> "Base";
            case PICO -> "Pico";
            case TAPER -> "Taper";
        };
    }

    public static String nombre(DayOfWeek dia) {
        return switch (dia) {
            case MONDAY -> "Lunes";
            case TUESDAY -> "Martes";
            case WEDNESDAY -> "Miércoles";
            case THURSDAY -> "Jueves";
            case FRIDAY -> "Viernes";
            case SATURDAY -> "Sábado";
            case SUNDAY -> "Domingo";
        };
    }

    /** Cómo se llama un ciclo en las listas: {@code Ciclo 3 · 10K · carrera 14/02/2027}. */
    public static String ciclo(long id, Distancia distancia, java.time.LocalDate carrera) {
        return "Ciclo " + id + " · " + nombre(distancia) + " · carrera " + EntradaPlan.formatearFecha(carrera);
    }

    /** Los bloques de una salida en una línea, con su ritmo: {@code 5' a 7:18–7:51 · 6 × (1' a 5:02–5:21 / 2' a 7:18–7:51)}. */
    public static String estructura(Salida s) {
        List<String> partes = new ArrayList<>();
        for (int i = 0; i < s.bloques().size(); i++) {
            partes.add(bloque(s.bloques().get(i), s.ritmos().get(i), s.ritmosPausa().get(i)));
        }
        return String.join(" · ", partes);
    }

    /** Un bloque con su ritmo y, si tiene pausa, el de la pausa (puede ser null). */
    public static String bloque(Bloque b, RangoRitmo ritmo, RangoRitmo pausa) {
        String trabajo = (b.minutos() != null ? minutos(b.minutos()) : numero(b.km()) + " km") + " a "
                + EntradaCorredor.formatearRango(ritmo);
        if (b.minutosPausa() == null || b.minutosPausa() <= 0) {
            return b.repeticiones() > 1 ? b.repeticiones() + " × " + trabajo : trabajo;
        }
        String descanso = minutos(b.minutosPausa()) + (pausa != null ? " a " + EntradaCorredor.formatearRango(pausa) : "");
        return (b.repeticiones() > 1 ? b.repeticiones() + " × " : "") + "(" + trabajo + " / " + descanso + ")";
    }

    /** {@code Día 2}; la carrera, con su fecha: {@code Carrera · mar 26/01}. */
    public static String dia(DiaPlan d) {
        if (d.rol() == RolDia.CARRERA) {
            String nombre = nombre(d.fecha().getDayOfWeek()).substring(0, 3).toLowerCase(Locale.ROOT);
            return String.format(Locale.ROOT, "Carrera · %s %02d/%02d", nombre, d.fecha().getDayOfMonth(),
                    d.fecha().getMonthValue());
        }
        return "Día " + d.numero();
    }

    /** {@code 8,5 km}. */
    public static String km(double km) {
        return String.format(Locale.ROOT, "%.1f km", km).replace('.', ',');
    }

    /** Minutos como {@code 5'} o {@code 1'30"}. */
    private static String minutos(double m) {
        long segundos = Math.round(m * 60);
        return segundos % 60 == 0 ? segundos / 60 + "'" : segundos / 60 + "'" + String.format(Locale.ROOT, "%02d", segundos % 60) + "\"";
    }

    /** Minutos como {@code 45 min} o {@code 1 h 05 min}, redondeados al minuto. */
    public static String duracion(double minutos) {
        long total = Math.round(minutos);
        if (total < 60) return total + " min";
        return String.format(Locale.ROOT, "%d h %02d min", total / 60, total % 60);
    }

    /** Una fracción (0,81) como {@code 81 %}. */
    public static String porcentaje(double fraccion) {
        return Math.round(fraccion * 100) + " %";
    }

    private static String numero(double v) {
        return (v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.1f", v)).replace('.', ',');
    }
}
