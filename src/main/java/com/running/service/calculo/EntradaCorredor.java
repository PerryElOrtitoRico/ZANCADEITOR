package com.running.service.calculo;

import java.util.Locale;

/**
 * Lectura, validación y formato de lo que el usuario escribe en la pestaña Corredor: FCU, ritmos (m:ss por km)
 * y distancias. Cada {@code leer...} lanza {@link IllegalArgumentException} con un mensaje listo para mostrar.
 */
public final class EntradaCorredor {

    public static final int FCU_MINIMA = 100;
    public static final int FCU_MAXIMA = 230;
    static final int RITMO_MINIMO_SEG_KM = 120; // 2:00
    static final int RITMO_MAXIMO_SEG_KM = 900; // 15:00
    static final double KM_MAXIMO = 100;

    private EntradaCorredor() {}

    /** null si la FCU es válida; 0 vale (todavía no la cargó). */
    public static String errorFcu(int fcu) {
        if (fcu == 0 || (fcu >= FCU_MINIMA && fcu <= FCU_MAXIMA)) return null;
        return "La FCU tiene que estar entre " + FCU_MINIMA + " y " + FCU_MAXIMA + " lpm.";
    }

    /** Un texto vacío es 0 (sin FCU). */
    public static int leerFcu(String texto) {
        String s = texto.trim();
        if (s.isEmpty()) return 0;
        int fcu;
        try {
            fcu = Integer.parseInt(s);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("La FCU tiene que ser un número entero de lpm.");
        }
        String error = errorFcu(fcu);
        if (error != null) throw new IllegalArgumentException(error);
        return fcu;
    }

    /** "5:30" a 330 s/km. */
    public static int leerRitmo(String texto) {
        String s = texto.trim();
        int dos = s.indexOf(':');
        String formato = "El ritmo se escribe como minutos:segundos, por ejemplo 5:30.";
        if (dos < 1 || s.length() - dos != 3 || !s.substring(0, dos).chars().allMatch(Character::isDigit)
                || !s.substring(dos + 1).chars().allMatch(Character::isDigit)) {
            throw new IllegalArgumentException(formato);
        }
        int min = Integer.parseInt(s.substring(0, dos));
        int seg = Integer.parseInt(s.substring(dos + 1));
        if (seg > 59) throw new IllegalArgumentException(formato);
        int total = min * 60 + seg;
        if (total < RITMO_MINIMO_SEG_KM || total > RITMO_MAXIMO_SEG_KM) {
            throw new IllegalArgumentException("El ritmo tiene que estar entre 2:00 y 15:00 por km.");
        }
        return total;
    }

    public static String formatearRitmo(int segKm) {
        return String.format(Locale.ROOT, "%d:%02d", segKm / 60, segKm % 60);
    }

    /** Distancia en km; admite coma o punto decimal. */
    public static double leerKm(String texto) {
        double km;
        try {
            km = Double.parseDouble(texto.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("La distancia tiene que ser un número en km.");
        }
        if (!(km > 0) || km > KM_MAXIMO) {
            throw new IllegalArgumentException("La distancia tiene que ser mayor que 0 y hasta " + (int) KM_MAXIMO + " km.");
        }
        return km;
    }

    /** 5.0 a "5", 21.0975 a "21,0975". */
    public static String formatearKm(double km) {
        String s = km == Math.rint(km) ? String.valueOf((long) km)
                : new java.math.BigDecimal(km).setScale(4, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
        return s.replace('.', ',');
    }
}
