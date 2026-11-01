package com.running.service.analisis;

import com.running.model.PlanGenerado;
import com.running.model.SemanaPlan;
import com.running.model.SesionGenerada;
import com.running.model.TipoSalida;
import com.running.model.Zona;
import com.running.registro.SalidaRegistro;
import com.running.service.calculo.ArmadorPlan;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Lo hecho de un ciclo contra su plan, listo para mostrar: resumen por semana, totales, lo hecho día por día y la
 * evolución de las marcas. Todo balance es estimado.
 */
public final class ProgresoCiclo {

    /** Lo hecho en un día: minutos y cómo terminó (de la última salida que lo dijo; null si ninguna). */
    public record Hecho(double minutos, Integer comoTermine) {}

    /**
     * Totales del ciclo. {@code cumplimiento} es hecho / planilla (0 sin planilla); {@code balanceEstimado} es la
     * fracción estimada del tiempo en baja intensidad sobre el tiempo evaluable (el que tiene FC o bloques), o null si
     * no hay nada evaluable. Los minutos y km
     * son los de las semanas del plan; lo hecho en otras fechas está en {@code fueraDelPlan}.
     */
    public record Totales(int salidas, double minutosPlanilla, double minutosHechos, double km, double cumplimiento,
                          Double balanceEstimado, AnalisisPlan.FueraDelPlan fueraDelPlan,
                          double minutosPlanillaHastaHoy) {
        /**
         * Hecho / lo planeado hasta hoy (0 si todavía no había nada planeado). Es lo que sirve para saber cómo se va
         * a mitad de ciclo; {@code cumplimiento} es contra el ciclo completo.
         */
        public double cumplimientoHastaHoy() {
            return minutosPlanillaHastaHoy > 0 ? minutosHechos / minutosPlanillaHastaHoy : 0;
        }
    }

    /** {@code evolucionMarcas}: por distancia (km), cada vez que mejoró la marca, en orden de fecha. */
    public record Datos(List<ResumenSemana> semanas, Totales totales, Map<LocalDate, Hecho> hechoPorDia,
                        Map<Double, List<Marca>> evolucionMarcas) {}

    private ProgresoCiclo() {}

    /**
     * @param todas las salidas del ciclo (las marcadas como borradas se ignoran)
     * @throws IllegalStateException si alguna salida tiene una fecha de inicio inválida
     */
    public static Datos calcular(long cicloId, PlanGenerado plan, List<SalidaRegistro> todas, List<Zona> zonas) {
        return calcular(cicloId, plan, todas, zonas, LocalDate.now());
    }

    /** Como {@link #calcular(long, PlanGenerado, List, List)}, con el «hoy» con que se mide el cumplimiento hasta hoy. */
    public static Datos calcular(long cicloId, PlanGenerado plan, List<SalidaRegistro> todas, List<Zona> zonas,
                                 LocalDate hoy) {
        // Las borradas en el celular no cuentan para nada
        List<SalidaRegistro> hechas = todas.stream().filter(s -> !s.estaBorrada()).toList();
        Map<String, SesionGenerada> sesiones = new HashMap<>();
        plan.semanas().forEach(s -> s.sesiones().forEach(x -> sesiones.put(x.id(), x)));
        // Antes de analizar: una fecha rota no tiene que tirar el análisis entero con un error críptico
        Map<String, LocalDate> fechas = new HashMap<>();
        for (SalidaRegistro s : hechas) fechas.put(s.id(), fechaDe(s));

        AnalisisPlan.Analisis analisis;
        try {
            // Con los lunes del plan: una fila por cada semana, también las que no tienen sesiones
            Map<Integer, LocalDate> lunes = new TreeMap<>();
            plan.semanas().forEach(s -> lunes.put(s.semana().numero(), s.semana().lunes()));
            analisis = AnalisisPlan.analizar(ArmadorPlan.armar(cicloId, plan, zonas),
                    new com.running.registro.RegistroArchivo(com.running.registro.RegistroArchivo.FORMATO,
                            com.running.registro.RegistroArchivo.VERSION, hechas), zonas, lunes);
        } catch (RuntimeException e) {
            throw new IllegalStateException("No se pudo analizar lo hecho: " + e.getMessage(), e);
        }
        List<ResumenSemana> semanas = analisis.semanas();
        return new Datos(semanas, totales(semanas, hechas.size(), analisis.fueraDelPlan(), plan, hoy), hechoPorDia(hechas, sesiones, fechas),
                evolucion(hechas, sesiones));
    }

    private static LocalDate fechaDe(SalidaRegistro s) {
        try {
            return LocalDate.parse(s.inicio().substring(0, 10));
        } catch (DateTimeParseException | IndexOutOfBoundsException | NullPointerException e) {
            throw new IllegalStateException("La salida " + s.id() + " tiene una fecha de inicio inválida: "
                    + s.inicio() + ".", e);
        }
    }

    private static Totales totales(List<ResumenSemana> semanas, int salidas, AnalisisPlan.FueraDelPlan fuera,
                                   PlanGenerado plan, LocalDate hoy) {
        double hastaHoy = 0;
        for (SemanaPlan semana : plan.semanas()) {
            for (SesionGenerada s : semana.sesiones()) {
                if (!s.dia().carrera() && !s.dia().fecha().isAfter(hoy)) hastaHoy += s.salida().minutos();
            }
        }
        double planilla = 0;
        double hecho = 0;
        double km = 0;
        double evaluable = 0;
        double bajaPonderada = 0;
        for (ResumenSemana r : semanas) {
            planilla += r.planilla();
            hecho += r.hecho();
            km += r.kmHechos();
            evaluable += r.evaluable();
            bajaPonderada += r.balanceEstimado() * r.evaluable();
        }
        Double balance = evaluable > 0 ? bajaPonderada / evaluable : null;
        return new Totales(salidas, planilla, hecho, km, planilla > 0 ? hecho / planilla : 0, balance, fuera,
                hastaHoy);
    }

    /** Una salida vinculada cuenta en el día de su sesión; una extra, en el suyo. */
    private static Map<LocalDate, Hecho> hechoPorDia(List<SalidaRegistro> hechas, Map<String, SesionGenerada> sesiones,
                                                     Map<String, LocalDate> fechas) {
        Map<LocalDate, Double> minutos = new TreeMap<>();
        Map<LocalDate, Integer> como = new HashMap<>();
        for (SalidaRegistro s : ordenadas(hechas)) {
            SesionGenerada sesion = s.idPlan() == null ? null : sesiones.get(s.idPlan());
            LocalDate dia = sesion != null ? sesion.dia().fecha() : fechas.get(s.id());
            minutos.merge(dia, s.segundos() / 60.0, Double::sum);
            if (s.comoTermine() != null) como.put(dia, s.comoTermine());
        }
        Map<LocalDate, Hecho> res = new LinkedHashMap<>();
        minutos.forEach((dia, m) -> res.put(dia, new Hecho(m, como.get(dia))));
        return res;
    }

    private static List<SalidaRegistro> ordenadas(List<SalidaRegistro> hechas) {
        List<SalidaRegistro> lista = new ArrayList<>(hechas);
        lista.sort(Comparator.comparing((SalidaRegistro s) -> s.inicio()).thenComparing(SalidaRegistro::id));
        return lista;
    }

    /** Solo cuentan las carreras, los tempos y las salidas extra de verdad (sin idPlan) (las demás del plan no son esfuerzos de marca). */
    private static Map<Double, List<Marca>> evolucion(List<SalidaRegistro> hechas, Map<String, SesionGenerada> sesiones) {
        List<SalidaRegistro> candidatas = new ArrayList<>();
        for (SalidaRegistro s : hechas) {
            // Con idPlan huérfano no se conoce el tipo (puede ser un trote suave del plan viejo): no entra
            if (s.idPlan() == null) {
                candidatas.add(s);
                continue;
            }
            SesionGenerada sesion = sesiones.get(s.idPlan());
            if (sesion != null && (sesion.salida().tipo() == TipoSalida.CARRERA
                    || sesion.salida().tipo() == TipoSalida.TEMPO)) {
                candidatas.add(s);
            }
        }
        candidatas.sort(Comparator.comparing((SalidaRegistro s) -> s.inicio()).thenComparing(SalidaRegistro::id));
        Map<Double, List<Marca>> res = new TreeMap<>();
        for (SalidaRegistro s : candidatas) {
            for (Marca m : Marcas.mejores(List.of(s), Marcas.DISTANCIAS)) {
                List<Marca> historia = res.computeIfAbsent(m.km(), k -> new ArrayList<>());
                if (historia.isEmpty() || m.ritmoSegKm() < historia.get(historia.size() - 1).ritmoSegKm()) {
                    historia.add(m);
                }
            }
        }
        return res;
    }
}
