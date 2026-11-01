package com.running.service.calculo;

import com.running.model.Bloque;
import com.running.model.Distancia;
import com.running.model.Fase;
import com.running.model.TipoSalida;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Nombres y formatos para mostrar el plan (en la pantalla y en el PDF). */
public final class Textos {

    private Textos() {}

    public static String nombre(TipoSalida tipo) {
        return switch (tipo) {
            case RECUPERACION -> "Recuperación";
            case FUNDACION -> "Fundación";
            case LARGA -> "Larga";
            case FINAL_RAPIDO -> "Final rápido";
            case TEMPO -> "Tempo";
            case CRUCERO -> "Crucero";
            case LARGA_VELOCIDAD -> "Larga con velocidad";
            case LARGA_FINAL_RAPIDO -> "Larga con final rápido";
            case FARTLEK -> "Fartlek";
            case CUESTAS -> "Cuestas";
            case SERIES_CORTAS -> "Series cortas";
            case SERIES_LARGAS -> "Series largas";
            case SERIES_MIXTAS -> "Series mixtas";
            case CARRERA -> "Carrera";
        };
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

    /** Los bloques en una línea, por ejemplo {@code 10 min Z2; 6 × (3 min Z4 + 2 min Z1)}. */
    public static String estructura(List<Bloque> bloques) {
        List<String> partes = new ArrayList<>();
        for (Bloque b : bloques) {
            String trabajo = (b.minutos() != null ? numero(b.minutos()) + " min" : numero(b.km()) + " km")
                    + " Z" + b.zona();
            if (b.minutosPausa() != null && b.minutosPausa() > 0) {
                String pausa = numero(b.minutosPausa()) + " min" + (b.zonaPausa() != null ? " Z" + b.zonaPausa() : "");
                trabajo = (b.repeticiones() > 1 ? "(" : "") + trabajo + " + " + pausa + (b.repeticiones() > 1 ? ")" : "");
            }
            partes.add(b.repeticiones() > 1 ? b.repeticiones() + " × " + trabajo : trabajo);
        }
        return String.join("; ", partes);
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
