package com.running.service.analisis;

import com.running.registro.BloquePlan;
import com.running.registro.PlanArchivo;
import com.running.registro.RegistroArchivo;
import com.running.registro.SalidaRegistro;
import com.running.registro.SesionPlan;
import com.running.registro.Vinculador;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.TreeMap;

/** Compara lo hecho con el plan, semana por semana, en km. */
public final class AnalisisPlan {

    private static final String CARRERA = "CARRERA";

    private AnalisisPlan() {}

    private static final class Acumulado {
        double planillaKm;
        double hechoKm;
        double minutos;
        double baja;
        double evaluable;
    }

    /** Lo hecho en fechas que no son de ninguna semana del plan: cuántas salidas, minutos y kilómetros. */
    public record FueraDelPlan(int salidas, double minutos, double km) {}

    /** El análisis completo: un resumen por semana y lo hecho fuera del plan. */
    public record Analisis(List<ResumenSemana> semanas, FueraDelPlan fueraDelPlan) {}

    /**
     * Un resumen por cada semana del plan, en orden. Una salida vinculada cuenta en la semana de su sesión; una extra
     * (o con {@code idPlan} que el plan ya no tiene) en la semana de su fecha; si cae fuera del plan va aparte. El
     * balance de lo hecho se estima con el planificado de la sesión vinculada.
     */
    public static Analisis analizar(PlanArchivo plan, RegistroArchivo registro) {
        Map<String, SesionPlan> sesiones = new HashMap<>();
        Map<Integer, Acumulado> semanas = new TreeMap<>();
        plan.semanas().forEach(s -> semanas.put(s.numero(), new Acumulado()));
        for (SesionPlan s : plan.sesiones()) {
            sesiones.put(s.id(), s);
            Acumulado a = semanas.computeIfAbsent(s.semana(), k -> new Acumulado());
            if (!CARRERA.equals(s.tipo())) a.planillaKm += s.km();
        }
        int salidasFuera = 0;
        double minutosFuera = 0;
        double metrosFuera = 0;
        for (SalidaRegistro sal : registro.vigentes()) {
            SesionPlan vinculada = sal.idPlan() == null ? null : sesiones.get(sal.idPlan());
            OptionalInt semana = vinculada != null ? OptionalInt.of(vinculada.semana())
                    : Vinculador.semanaDe(plan, LocalDate.parse(fechaDe(sal)));
            if (semana.isEmpty()) {
                salidasFuera++;
                minutosFuera += sal.segundos() / 60.0;
                metrosFuera += sal.metros();
                continue;
            }
            if (vinculada != null && CARRERA.equals(vinculada.tipo())) continue;
            Acumulado a = semanas.get(semana.getAsInt());
            double minutos = sal.segundos() / 60.0;
            a.hechoKm += sal.metros() / 1000.0;
            a.minutos += minutos;
            double fraccion = vinculada == null ? -1 : fraccionBaja(vinculada);
            if (fraccion >= 0) {
                a.baja += minutos * fraccion;
                a.evaluable += minutos;
            }
        }
        List<ResumenSemana> resumen = new ArrayList<>();
        semanas.forEach((n, a) -> resumen.add(new ResumenSemana(n, a.planillaKm, a.hechoKm, a.minutos,
                a.planillaKm > 0 ? a.hechoKm / a.planillaKm : 0, a.evaluable > 0 ? a.baja / a.evaluable : 0,
                a.evaluable)));
        return new Analisis(List.copyOf(resumen), new FueraDelPlan(salidasFuera, minutosFuera, metrosFuera / 1000.0));
    }

    /** Fecha (AAAA-MM-DD) del inicio de la salida. */
    static String fechaDe(SalidaRegistro s) {
        return s.inicio().substring(0, 10);
    }

    /**
     * Fracción del tiempo de la sesión en Z1 y Z2 según sus bloques (-1 sin bloques). Los bloques en km se pasan a
     * minutos con el punto medio de su ritmo. Un bloque con repeticiones en Z3 o más cuenta entero como no suave,
     * igual que en el generador.
     */
    private static double fraccionBaja(SesionPlan s) {
        double total = 0;
        double baja = 0;
        for (BloquePlan b : s.bloques()) {
            double medio = (b.ritmoMinSegKm() + b.ritmoMaxSegKm()) / 2.0;
            double trabajo = b.minutos() != null ? b.minutos() : (b.km() != null ? b.km() * medio / 60.0 : 0);
            double pausa = b.minutosPausa() != null ? b.minutosPausa() : 0;
            total += b.repeticiones() * (trabajo + pausa);
            if (b.zona() >= 3 && b.repeticiones() > 1) continue;
            if (b.zona() <= 2) baja += b.repeticiones() * trabajo;
            if (b.zonaPausa() != null && b.zonaPausa() <= 2) baja += b.repeticiones() * pausa;
        }
        return total > 0 ? baja / total : -1;
    }
}
