package com.running.service.calculo;

import com.running.model.BloquePrograma;
import com.running.model.Corredor;
import com.running.model.Distancia;
import com.running.model.Parametros;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * Lectura y armado de lo que el usuario elige en la pestaña Plan. Lanza {@link IllegalArgumentException} con un
 * mensaje listo para mostrar.
 */
public final class EntradaPlan {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/uuuu")
            .withResolverStyle(java.time.format.ResolverStyle.STRICT);

    private EntradaPlan() {}

    /** Fecha escrita como día/mes/año ({@code 14/02/2027}). */
    public static LocalDate leerFecha(String texto) {
        try {
            return LocalDate.parse(texto.trim(), FECHA);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("La fecha se escribe como día/mes/año, por ejemplo 14/02/2027.");
        }
    }

    public static String formatearFecha(LocalDate fecha) {
        return fecha.format(FECHA);
    }

    /** Los parámetros del plan; sin ritmos de McMillan cargados no se puede generar. */
    public static Parametros parametros(Distancia distancia, LocalDate carrera, int nivel, int dias, LocalDate inicio,
                                        List<BloquePrograma> bloques, Corredor corredor) {
        if (corredor.ritmos() == null) {
            throw new IllegalArgumentException("Cargá el PDF de McMillan o tus ritmos en la pestaña Corredor.");
        }
        java.util.List<String> faltan = new java.util.ArrayList<>();
        String[][] obligatorios = {{com.running.model.RitmosMcMillan.RECOVERY, "Recovery"},
                {com.running.model.RitmosMcMillan.EASY, "Easy"}, {com.running.model.RitmosMcMillan.LONG, "Long"},
                {com.running.model.RitmosMcMillan.TEMPO, "Tempo"}, {com.running.model.RitmosMcMillan.CRUISE, "Cruise"}};
        for (String[] o : obligatorios) if (!corredor.ritmos().entrenamiento().containsKey(o[0])) faltan.add(o[1]);
        java.util.Map<Integer, com.running.model.RangoRitmo> speed = corredor.ritmos().speed().get(corredor.perfil());
        for (int metros : new int[]{400, 1000, 1200}) {
            if (speed == null || !speed.containsKey(metros)) faltan.add("Speed " + metros + " m");
        }
        if (!faltan.isEmpty()) {
            throw new IllegalArgumentException("Faltan ritmos en la pestaña Corredor: " + String.join(", ", faltan) + ".");
        }
        return new Parametros(distancia, carrera, nivel, dias, inicio, List.copyOf(bloques));
    }

    /** El lunes siguiente a {@code hoy} (o el mismo día si ya es lunes): inicio por defecto de la programación. */
    public static LocalDate proximoLunes(LocalDate hoy) {
        return hoy.with(java.time.temporal.TemporalAdjusters.nextOrSame(java.time.DayOfWeek.MONDAY));
    }
}
