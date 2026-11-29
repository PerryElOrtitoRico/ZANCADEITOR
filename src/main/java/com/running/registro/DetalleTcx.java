package com.running.registro;

import java.util.List;

/**
 * Lo que trae un TCX además del resumen de la salida. {@code segundosTotales} va del primer al último punto (pausas
 * incluidas); {@code pausas} cuenta los cortes de 3 s o más entre puntos. {@code vueltas} se guarda solo si hay más de
 * una. Lo que el TCX no trae queda en null (y {@code vueltas} vacía).
 */
public record DetalleTcx(String deporte, String dispositivo, String notas, Integer segundosTotales, Integer pausas,
                         Integer subida, Integer bajada, Integer fcMax, Integer cadencia, List<VueltaTcx> vueltas) {

    public DetalleTcx {
        vueltas = vueltas == null ? List.of() : List.copyOf(vueltas);
    }

    /** true si no trae nada: así un TCX que solo tiene el resumen (Mi Fitness) no guarda un detalle vacío. */
    public boolean estaVacio() {
        return deporte == null && dispositivo == null && notas == null && segundosTotales == null && pausas == null
                && subida == null && bajada == null && fcMax == null && cadencia == null && vueltas.isEmpty();
    }

    /** El detalle en líneas de texto, para mostrarlo igual en el celular y en la PC. */
    public String texto() {
        StringBuilder t = new StringBuilder();
        if (segundosTotales != null) {
            t.append("Tiempo total: ").append(tiempo(segundosTotales));
            if (pausas != null && pausas > 0) t.append(" (").append(pausas).append(pausas == 1 ? " pausa)" : " pausas)");
            t.append('\n');
        }
        if (subida != null || bajada != null) {
            t.append("Desnivel: +").append(subida == null ? 0 : subida).append(" m / -")
                    .append(bajada == null ? 0 : bajada).append(" m\n");
        }
        if (fcMax != null) t.append("FC máxima: ").append(fcMax).append(" ppm\n");
        if (cadencia != null) t.append("Cadencia media: ").append(cadencia).append(" ppm\n");
        if (!vueltas.isEmpty()) {
            t.append("Vueltas:\n");
            for (int i = 0; i < vueltas.size(); i++) {
                VueltaTcx v = vueltas.get(i);
                t.append("  ").append(i + 1).append(". ").append(String.format(java.util.Locale.ROOT, "%.2f km",
                        v.metros() / 1000.0)).append(" en ").append(tiempo(v.segundos()));
                if (v.metros() > 0) t.append(" · ").append(tiempo((int) Math.round(v.segundos() * 1000.0 / v.metros()))).append("/km");
                if (v.fcMedia() != null) t.append(" · FC ").append(v.fcMedia());
                if (v.subida() != null && v.subida() > 0) t.append(" · +").append(v.subida()).append(" m");
                if ("Resting".equalsIgnoreCase(v.intensidad())) t.append(" · descanso");
                t.append('\n');
            }
        }
        if (notas != null) t.append("Nota del archivo: ").append(notas).append('\n');
        if (dispositivo != null) t.append("Registrado con: ").append(dispositivo).append('\n');
        return t.toString().strip();
    }

    /** "m:ss" o "h:mm:ss". */
    static String tiempo(int segundos) {
        int h = segundos / 3600, m = segundos / 60 % 60, s = segundos % 60;
        return h > 0 ? String.format(java.util.Locale.ROOT, "%d:%02d:%02d", h, m, s)
                : String.format(java.util.Locale.ROOT, "%d:%02d", m, s);
    }
}
