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
        return new Parametros(distancia, carrera, nivel, dias, inicio, List.copyOf(bloques));
    }

    /** El lunes siguiente a {@code hoy} (o el mismo día si ya es lunes): inicio por defecto de la programación. */
    public static LocalDate proximoLunes(LocalDate hoy) {
        return hoy.with(java.time.temporal.TemporalAdjusters.nextOrSame(java.time.DayOfWeek.MONDAY));
    }
}
