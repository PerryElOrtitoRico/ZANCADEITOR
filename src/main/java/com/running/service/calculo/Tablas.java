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
import java.util.List;
import java.util.Map;

/**
 * Tablas del método, editables como JSON. {@link #originales()} carga las de {@code tablas-originales.json}.
 *
 * @param multiplicadores volumen semanal / km de la carrera, por distancia, nivel (1 a 3) y fase
 * @param larga           regla de la larga
 * @param balance         rango de la fracción de tiempo suave (Z1 y Z2), por fase
 * @param calidad         salidas de calidad por fase y grupo de distancias
 * @param ritmoZona       ritmo de McMillan de cada zona
 * @param menu            niveles de cada tipo de salida, con sus bloques (la hoja Tipos)
 * @param escalon         parámetros del volumen escalonado
 */
public record Tablas(
        Map<Distancia, Map<Integer, Multiplicadores>> multiplicadores,
        ReglaLarga larga,
        Map<Fase, Rango> balance,
        List<CalidadFase> calidad,
        List<RitmoZona> ritmoZona,
        Map<TipoSalida, List<NivelSalida>> menu,
        ReglaEscalon escalon) {

    /** 5K y 10K comparten reglas de calidad; media y maratón, otras. */
    public enum GrupoDistancia {
        CORTA, LARGA;

        public static GrupoDistancia de(Distancia d) {
            return d == Distancia.K5 || d == Distancia.K10 ? CORTA : LARGA;
        }
    }

    private static final String RECURSO = "/tablas-originales.json";

    /** Las tablas originales, tal como vienen en el recurso (una copia nueva en cada llamada). */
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

    /** Rellena con los valores originales lo que falte en unas tablas guardadas antes de que existiera. */
    public static Tablas completar(Tablas g) {
        Tablas o = originales();
        ReglaLarga l = g.larga();
        if (l != null && l.topeMinutosPocosDias() == null) {
            l = new ReglaLarga(l.minFraccion(), l.maxFraccion(), l.topeKm(), l.topeMinutos(),
                    o.larga().topeMinutosPocosDias());
        }
        return new Tablas(g.multiplicadores(), l, g.balance(), g.calidad(), g.ritmoZona(), g.menu(),
                g.escalon() == null ? o.escalon() : g.escalon());
    }

    /** Las calidades de una fase para la distancia; vacía si no hay regla. */
    public List<TipoSalida> calidad(Fase fase, Distancia distancia) {
        GrupoDistancia g = GrupoDistancia.de(distancia);
        for (CalidadFase c : calidad) {
            if (c.fase() == fase && c.grupo() == g) return c.tipos();
        }
        return List.of();
    }

    /** km de la carrera de cada distancia. */
    public static double km(Distancia d) {
        return switch (d) {
            case K5 -> 5;
            case K10 -> 10;
            case MEDIA -> 21.1;
            case MARATON -> 42.2;
        };
    }
}
