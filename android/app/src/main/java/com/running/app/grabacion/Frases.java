package com.running.app.grabacion;

import java.util.Locale;

/** Números dichos en voz y mostrados en pantalla, con coma decimal. */
public final class Frases {

    private Frases() {}

    /** «4 50» (se lee «cuatro cincuenta»). */
    public static String ritmoDicho(int segKm) {
        return (segKm / 60) + " " + String.format(Locale.ROOT, "%02d", segKm % 60);
    }

    /** «4:50». */
    public static String ritmo(int segKm) {
        return (segKm / 60) + ":" + String.format(Locale.ROOT, "%02d", segKm % 60);
    }

    /** «1 kilómetro», «3,25 kilómetros», «400 metros». */
    public static String distanciaDicha(double metros) {
        if (metros < 1000) return Math.round(metros) + " metros";
        double km = Math.round(metros / 10) / 100.0;
        String n = km == Math.rint(km) ? String.valueOf((long) km) : String.valueOf(km).replace('.', ',');
        return n + (km == 1 ? " kilómetro" : " kilómetros");
    }

    /** «15 minutos 40», «1 hora 5 minutos», «40 segundos». */
    public static String tiempoDicho(double segundos) {
        long s = Math.round(segundos);
        long h = s / 3600;
        long m = (s % 3600) / 60;
        long r = s % 60;
        StringBuilder t = new StringBuilder();
        if (h > 0) t.append(h).append(h == 1 ? " hora" : " horas");
        if (m > 0) t.append(t.length() > 0 ? " " : "").append(m).append(m == 1 ? " minuto" : " minutos");
        if (h == 0 && r > 0) t.append(t.length() > 0 ? " " + r : r + (r == 1 ? " segundo" : " segundos"));
        return t.length() == 0 ? "0 segundos" : t.toString();
    }

    /** «1:05:30» o «15:40». */
    public static String tiempo(double segundos) {
        long s = Math.round(segundos);
        return s >= 3600 ? String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60)
                : String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }

    /** «3,25 km». */
    public static String km(double metros) {
        return String.format(Locale.ROOT, "%.2f", metros / 1000).replace('.', ',') + " km";
    }
}
