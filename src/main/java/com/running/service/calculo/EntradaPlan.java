package com.running.service.calculo;

import com.running.model.Corredor;
import com.running.model.Distancia;
import com.running.model.Parametros;
import com.running.model.PlanGenerado;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Optional;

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

    /** Los parámetros del plan con la FCU del corredor; sin FCU cargada no se puede generar. */
    public static Parametros parametros(Distancia distancia, LocalDate carrera, int nivel, int dias, Corredor corredor,
                                        LocalDate hoy) {
        if (corredor.fcu() <= 0) {
            throw new IllegalArgumentException("Para generar el plan primero cargá tu FCU en la pestaña Corredor.");
        }
        return new Parametros(distancia, carrera, nivel, dias, corredor.fcu(), hoy);
    }

    /**
     * El «hoy» con que se arma el plan. Al regenerar un ciclo que ya existe vale el que se guardó con él, así las
     * semanas (y con ellas lo hecho) no se corren; un ciclo nuevo usa la fecha de {@code ahora}.
     */
    public static LocalDate hoyDelCiclo(Optional<PlanGenerado> existente, LocalDate ahora) {
        return existente.map(p -> p.parametros().hoy()).orElse(ahora);
    }

    /** El ritmo de Z2 (s/km) si el corredor lo cargó; null si no. */
    public static Integer ritmoZ2(Corredor corredor) {
        return corredor.ritmosSegKm().get(2);
    }
}
