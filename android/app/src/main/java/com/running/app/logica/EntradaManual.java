package com.running.app.logica;

import com.running.registro.RegistroMutable;
import java.time.DateTimeException;
import java.time.LocalDate;

/** Lee lo que se escribe a mano al cargar una salida sin archivo. Todo error es un {@link IllegalArgumentException} en español. */
public final class EntradaManual {

    private static final int MAXIMO_SEGUNDOS = 24 * 3600;
    private static final double MAXIMO_KM = 100;

    private EntradaManual() {
    }

    /** "30:07" (min:seg), "1:05:00" (h:min:seg) o "45" (minutos), en segundos. */
    public static int segundos(String texto) {
        String mal = "Escribí el tiempo como 45 (minutos), 30:07 (min:seg) o 1:05:00 (h:min:seg).";
        String[] p = texto == null ? new String[0] : texto.trim().split(":", -1);
        long total;
        try {
            if (p.length == 1) {
                total = Long.parseLong(p[0]) * 60;
            } else if (p.length == 2) {
                total = Long.parseLong(p[0]) * 60 + seg(p[1], mal);
            } else if (p.length == 3) {
                total = Long.parseLong(p[0]) * 3600 + minutos(p[1], mal) * 60 + seg(p[2], mal);
            } else {
                throw new IllegalArgumentException(mal);
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(mal);
        }
        if (total <= 0 || total > MAXIMO_SEGUNDOS) throw new IllegalArgumentException(mal);
        return (int) total;
    }

    private static long seg(String s, String mal) {
        long v = Long.parseLong(s);
        if (v < 0 || v > 59) throw new IllegalArgumentException(mal);
        return v;
    }

    private static long minutos(String s, String mal) {
        return seg(s, mal);
    }

    /** FC media en ppm; vacío es null (sin dato). */
    public static Integer fc(String texto) {
        if (texto == null || texto.isBlank()) return null;
        String mal = "La FC media tiene que ser un número entero de pulsaciones por minuto, entre "
                + RegistroMutable.FC_MINIMA + " y " + RegistroMutable.FC_MAXIMA + ".";
        try {
            int v = Integer.parseInt(texto.trim());
            if (v < RegistroMutable.FC_MINIMA || v > RegistroMutable.FC_MAXIMA) throw new IllegalArgumentException(mal);
            return v;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(mal);
        }
    }

    /** Kilómetros con coma o punto ("3,934") a metros. */
    public static int metros(String texto) {
        String mal = "La distancia tiene que ser un número en km, mayor que 0 y hasta " + (int) MAXIMO_KM + ".";
        double km;
        try {
            km = Double.parseDouble(texto == null ? "" : texto.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(mal);
        }
        if (!(km > 0) || km > MAXIMO_KM) throw new IllegalArgumentException(mal);
        return (int) Math.round(km * 1000);
    }

    /** "2026-11-01" → "2026-11-01T00:00:00" (el inicio de una salida manual, sin hora). */
    public static String inicio(String fecha) {
        try {
            return LocalDate.parse(fecha == null ? "" : fecha.trim()) + "T00:00:00";
        } catch (DateTimeException e) {
            throw new IllegalArgumentException("Escribí la fecha como AAAA-MM-DD, por ejemplo 2026-11-01.");
        }
    }
}
