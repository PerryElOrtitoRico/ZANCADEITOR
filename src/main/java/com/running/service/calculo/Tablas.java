package com.running.service.calculo;

import com.google.gson.Gson;
import com.running.model.Distancia;
import com.running.model.Fase;
import com.running.model.TipoSalida;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Tablas del método 80/20, editables como JSON. {@link #originales()} carga las del libro
 * desde {@code tablas-originales.json}.
 *
 * @param planes semanas por fase y carga de cada nivel, por distancia
 * @param factorDias factor de la carga según los días por semana (2 a 7)
 * @param descansos días de descanso según los días por semana (lunes = 0)
 * @param repartoDias fracción de la carga semanal que corresponde a cada día (lunes a domingo)
 * @param factorRecuperacion factor de la carga en las semanas de recuperación
 * @param taper1 factores de carga con un taper de una semana
 * @param taper2 factores de carga con un taper de dos semanas
 * @param balance rango de la fracción de tiempo en baja intensidad, por fase
 * @param calidad tipos de salida de calidad (martes y viernes) por fase y distancia
 * @param menu niveles de cada tipo de salida, con sus bloques
 */
public record Tablas(
        Map<Distancia, TablaPlan> planes,
        Map<Integer, Double> factorDias,
        Map<Integer, List<Integer>> descansos,
        double[] repartoDias,
        double factorRecuperacion,
        double[] taper1,
        double[] taper2,
        Map<Fase, Rango> balance,
        List<ReglaCalidad> calidad,
        Map<TipoSalida, List<NivelSalida>> menu) {

    private static final String RECURSO = "/tablas-originales.json";

    /** Las tablas del libro, tal como vienen en el recurso (una copia nueva en cada llamada). */
    public static Tablas originales() {
        try (InputStream in = Tablas.class.getResourceAsStream(RECURSO)) {
            if (in == null) throw new IllegalStateException("Falta el recurso " + RECURSO);
            try (Reader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                return new Gson().fromJson(r, Tablas.class);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // Los arreglos se comparan por contenido (el equals por defecto de un record los compara por referencia).
    @Override
    public boolean equals(Object o) {
        return o instanceof Tablas t
                && Objects.equals(planes, t.planes)
                && Objects.equals(factorDias, t.factorDias)
                && Objects.equals(descansos, t.descansos)
                && Arrays.equals(repartoDias, t.repartoDias)
                && Double.compare(factorRecuperacion, t.factorRecuperacion) == 0
                && Arrays.equals(taper1, t.taper1)
                && Arrays.equals(taper2, t.taper2)
                && Objects.equals(balance, t.balance)
                && Objects.equals(calidad, t.calidad)
                && Objects.equals(menu, t.menu);
    }

    @Override
    public int hashCode() {
        return Objects.hash(planes, factorDias, descansos, Arrays.hashCode(repartoDias), factorRecuperacion,
                Arrays.hashCode(taper1), Arrays.hashCode(taper2), balance, calidad, menu);
    }
}
