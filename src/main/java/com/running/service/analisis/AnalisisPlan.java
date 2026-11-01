package com.running.service.analisis;

import com.running.model.Zona;
import com.running.registro.BloquePlan;
import com.running.registro.PlanArchivo;
import com.running.registro.RegistroArchivo;
import com.running.registro.SalidaRegistro;
import com.running.registro.SesionPlan;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Compara lo hecho con el plan, semana por semana. */
public final class AnalisisPlan {

    private static final String CARRERA = "CARRERA";
    /** Mismo ritmo de referencia que usa el generador para pasar km a minutos sin ritmo cargado. */
    private static final int RITMO_REFERENCIA_SEG_KM = 420;

    private AnalisisPlan() {}

    /** Acumulador de una semana. */
    private static final class Acumulado {
        double planilla;
        double hecho;
        double metros;
        double baja;
        double evaluable;
    }

    /** Lo hecho en fechas que no son de ninguna semana del plan: cuántas salidas, minutos y kilómetros. */
    public record FueraDelPlan(int salidas, double minutos, double km) {}

    /** El análisis completo: un resumen por semana y lo hecho fuera del plan. */
    public record Analisis(List<ResumenSemana> semanas, FueraDelPlan fueraDelPlan) {}

    /**
     * Un resumen por cada semana del plan, en orden (también las que no tienen sesiones). Una salida vinculada cuenta en la semana de su sesión; una
     * extra (o con {@code idPlan} que el plan ya no tiene) en la semana de su fecha; si cae fuera del plan no está
     * acá (ver {@link #analizar}).
     */
    public static List<ResumenSemana> resumir(PlanArchivo plan, RegistroArchivo registro, List<Zona> zonas) {
        return analizar(plan, registro, zonas).semanas();
    }

    /**
     * Como {@link #resumir}, pero con lo hecho fuera del plan aparte, para no perderlo de vista. Las semanas sin
     * sesiones entre la primera y la última se deducen de las demás; para contar también las de los extremos hay que
     * pasar los lunes ({@link #analizar(PlanArchivo, RegistroArchivo, List, Map)}).
     */
    public static Analisis analizar(PlanArchivo plan, RegistroArchivo registro, List<Zona> zonas) {
        TreeMap<Integer, LocalDate> lunes = new TreeMap<>();
        for (SesionPlan s : plan.sesiones()) lunes.putIfAbsent(s.semana(), lunesDe(LocalDate.parse(s.fecha())));
        if (!lunes.isEmpty()) {
            int primera = lunes.firstKey();
            int ultima = lunes.lastKey();
            LocalDate base = lunes.get(primera);
            for (int n = primera; n <= ultima; n++) lunes.putIfAbsent(n, base.plusWeeks(n - primera));
        }
        return analizar(plan, registro, zonas, lunes);
    }

    /**
     * Como {@link #analizar(PlanArchivo, RegistroArchivo, List)}, con el lunes de cada semana del plan (número de
     * semana a lunes): así hay una fila por cada semana, tenga o no sesiones.
     */
    public static Analisis analizar(PlanArchivo plan, RegistroArchivo registro, List<Zona> zonas,
                                    Map<Integer, LocalDate> lunesDeSemana) {
        Map<String, SesionPlan> sesiones = new HashMap<>();
        Map<Integer, Acumulado> semanas = new TreeMap<>();
        Map<LocalDate, Integer> semanaDelLunes = new HashMap<>();
        lunesDeSemana.forEach((n, l) -> {
            semanas.put(n, new Acumulado());
            semanaDelLunes.put(l, n);
        });
        for (SesionPlan s : plan.sesiones()) {
            sesiones.put(s.id(), s);
            Acumulado a = semanas.computeIfAbsent(s.semana(), k -> new Acumulado());
            if (!CARRERA.equals(s.tipo())) a.planilla += s.minutos();
            semanaDelLunes.putIfAbsent(lunesDe(LocalDate.parse(s.fecha())), s.semana());
        }
        double ritmoZ2 = ritmoZ2(zonas);
        int salidasFuera = 0;
        double minutosFuera = 0;
        double metrosFuera = 0;

        for (SalidaRegistro sal : registro.vigentes()) {
            SesionPlan vinculada = sal.idPlan() == null ? null : sesiones.get(sal.idPlan());
            Integer semana = vinculada != null
                    ? Integer.valueOf(vinculada.semana())
                    : semanaDelLunes.get(lunesDe(LocalDate.parse(fechaDe(sal))));
            if (semana == null) {
                salidasFuera++;
                minutosFuera += sal.segundos() / 60.0;
                metrosFuera += sal.metros();
                continue;
            }
            Acumulado a = semanas.get(semana);
            a.metros += sal.metros();
            if (vinculada != null && CARRERA.equals(vinculada.tipo())) continue;
            double minutos = sal.segundos() / 60.0;
            a.hecho += minutos;
            if (vinculada != null) {
                double fraccion = fraccionBaja(vinculada, ritmoZ2);
                // Una sesión sin bloques no dice en qué zona se corrió: queda fuera del balance
                if (fraccion >= 0) {
                    a.baja += minutos * fraccion;
                    a.evaluable += minutos;
                }
            } else if (sal.fcMedia() != null) {
                if (zonaDeFc(sal.fcMedia(), zonas) <= 2) a.baja += minutos;
                a.evaluable += minutos;
            }
        }

        List<ResumenSemana> resumen = new ArrayList<>();
        semanas.forEach((n, a) -> resumen.add(new ResumenSemana(n, a.planilla, a.hecho, a.metros / 1000.0,
                a.planilla > 0 ? a.hecho / a.planilla : 0, a.evaluable > 0 ? a.baja / a.evaluable : 0,
                a.evaluable)));
        return new Analisis(List.copyOf(resumen), new FueraDelPlan(salidasFuera, minutosFuera, metrosFuera / 1000.0));
    }

    /** Fecha (AAAA-MM-DD) del inicio de la salida. */
    static String fechaDe(SalidaRegistro s) {
        return s.inicio().substring(0, 10);
    }

    private static LocalDate lunesDe(LocalDate fecha) {
        return fecha.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private static double ritmoZ2(List<Zona> zonas) {
        for (Zona z : zonas) {
            if (z.numero() == 2 && z.ritmoSegKm() != null) return z.ritmoSegKm();
        }
        return RITMO_REFERENCIA_SEG_KM;
    }

    /**
     * Fracción del tiempo de la sesión en Z1 y Z2, según sus bloques (-1 si no tiene bloques con tiempo). Un bloque con repeticiones en Z3 o más
     * cuenta entero (pausas incluidas) como no bajo, igual que en el generador del plan.
     */
    private static double fraccionBaja(SesionPlan s, double ritmoZ2) {
        double total = 0;
        double baja = 0;
        for (BloquePlan b : s.bloques()) {
            double trabajo = b.minutos() != null ? b.minutos() : (b.km() != null ? b.km() * ritmoZ2 / 60.0 : 0);
            double pausa = b.minutosPausa() != null ? b.minutosPausa() : 0;
            total += b.repeticiones() * (trabajo + pausa);
            if (b.zona() >= 3 && b.repeticiones() > 1) continue;
            if (b.zona() <= 2) baja += b.repeticiones() * trabajo;
            if (b.zonaPausa() != null && b.zonaPausa() <= 2) baja += b.repeticiones() * pausa;
        }
        return total > 0 ? baja / total : -1;
    }

    /** Zona de una FC media: la que la contiene o, en un hueco, la más cercana (en un empate, la más alta). */
    private static int zonaDeFc(int fc, List<Zona> zonas) {
        int mejor = 1;
        int mejorDistancia = Integer.MAX_VALUE;
        for (Zona z : zonas) {
            int distancia;
            if (fc < z.fcMin()) distancia = z.fcMin() - fc;
            else if (z.fcMax() != null && fc > z.fcMax()) distancia = fc - z.fcMax();
            else distancia = 0;
            if (distancia <= mejorDistancia) {
                mejor = z.numero();
                mejorDistancia = distancia;
            }
        }
        return mejor;
    }
}
