package com.running.service.analisis;

import com.running.model.PlanGenerado;
import com.running.model.SemanaPlan;
import com.running.model.SesionGenerada;
import com.running.model.TipoSalida;
import com.running.registro.DetalleTcx;
import com.running.registro.PlanArchivo;
import com.running.registro.SalidaRegistro;
import com.running.registro.SesionPlan;
import com.running.registro.VueltasContraPlan;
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
 * Lo hecho de un ciclo contra su plan, listo para mostrar: resumen por semana, totales, lo hecho por sesión y la
 * evolución de las marcas. Todo balance es estimado.
 */
public final class ProgresoCiclo {

    /**
     * Lo hecho en una sesión del plan: km, minutos y cómo terminó (de la última salida que lo dijo; null si ninguna).
     * {@code detalle} es el texto de la FC media y el detalle de los TCX de sus salidas (null si ninguna trae).
     */
    public record Hecho(double km, double minutos, Integer comoTermine, String detalle) {
        public Hecho(double km, double minutos, Integer comoTermine) {
            this(km, minutos, comoTermine, null);
        }
    }

    /**
     * Totales del ciclo en km. {@code cumplimiento} es hecho / planilla (0 sin planilla); {@code balanceEstimado} la
     * fracción estimada de tiempo suave sobre el evaluable, o null si no hay nada evaluable. Lo hecho en fechas fuera
     * del plan está en {@code fueraDelPlan}. {@code kmPlanillaHastaHoy} suma las semanas que ya empezaron.
     */
    public record Totales(int salidas, double kmPlanilla, double kmHechos, double minutosHechos, double cumplimiento,
                          Double balanceEstimado, AnalisisPlan.FueraDelPlan fueraDelPlan, double kmPlanillaHastaHoy) {
        /** Hecho / lo planeado en las semanas que ya empezaron (0 si todavía no empezó ninguna). */
        public double cumplimientoHastaHoy() {
            return kmPlanillaHastaHoy > 0 ? kmHechos / kmPlanillaHastaHoy : 0;
        }
    }

    /** {@code hechoPorSesion}: por id de sesión; {@code evolucionMarcas}: por distancia (km), cada vez que mejoró. */
    public record Datos(List<ResumenSemana> semanas, Totales totales, Map<String, Hecho> hechoPorSesion,
                        Map<Double, List<Marca>> evolucionMarcas) {}

    private ProgresoCiclo() {}

    /**
     * @param todas las salidas del ciclo (las marcadas como borradas se ignoran)
     * @throws IllegalStateException si alguna salida tiene una fecha de inicio inválida
     */
    public static Datos calcular(long cicloId, PlanGenerado plan, List<SalidaRegistro> todas) {
        return calcular(cicloId, plan, todas, LocalDate.now());
    }

    /**
     * Como {@link #calcular(long, PlanGenerado, List)}; {@code zapatillas} (id → «Marca Modelo») suma al detalle con
     * qué zapatilla se hizo cada salida. Las de id desconocido no la muestran.
     */
    public static Datos calcular(long cicloId, PlanGenerado plan, List<SalidaRegistro> todas,
                                 Map<String, String> zapatillas) {
        return calcular(cicloId, plan, todas, LocalDate.now(), zapatillas);
    }

    /** Como {@link #calcular(long, PlanGenerado, List)}, con el «hoy» con que se mide el cumplimiento hasta hoy. */
    public static Datos calcular(long cicloId, PlanGenerado plan, List<SalidaRegistro> todas, LocalDate hoy) {
        return calcular(cicloId, plan, todas, hoy, Map.of());
    }

    static Datos calcular(long cicloId, PlanGenerado plan, List<SalidaRegistro> todas, LocalDate hoy,
                          Map<String, String> zapatillas) {
        List<SalidaRegistro> hechas = todas.stream().filter(s -> !s.estaBorrada()).toList();
        Map<String, SesionGenerada> sesiones = new HashMap<>();
        plan.semanas().forEach(s -> s.sesiones().forEach(x -> sesiones.put(x.id(), x)));
        for (SalidaRegistro s : hechas) fechaDe(s);
        AnalisisPlan.Analisis analisis;
        PlanArchivo archivo = ArmadorPlan.armar(cicloId, plan, List.of());
        try {
            analisis = AnalisisPlan.analizar(archivo,
                    new com.running.registro.RegistroArchivo(com.running.registro.RegistroArchivo.FORMATO,
                            com.running.registro.RegistroArchivo.VERSION, hechas));
        } catch (RuntimeException e) {
            throw new IllegalStateException("No se pudo analizar lo hecho: " + e.getMessage(), e);
        }
        List<ResumenSemana> semanas = analisis.semanas();
        return new Datos(semanas, totales(semanas, hechas.size(), analisis.fueraDelPlan(), plan, hoy),
                hechoPorSesion(hechas, sesiones, archivo, zapatillas), evolucion(hechas, sesiones));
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
            if (!semana.semana().lunes().isAfter(hoy)) hastaHoy += semana.planillaKm();
        }
        double planilla = 0;
        double hecho = 0;
        double minutos = 0;
        double evaluable = 0;
        double bajaPonderada = 0;
        for (ResumenSemana r : semanas) {
            planilla += r.planillaKm();
            hecho += r.hechoKm();
            minutos += r.minutosHechos();
            evaluable += r.evaluable();
            bajaPonderada += r.balanceEstimado() * r.evaluable();
        }
        Double balance = evaluable > 0 ? bajaPonderada / evaluable : null;
        return new Totales(salidas, planilla, hecho, minutos, planilla > 0 ? hecho / planilla : 0, balance, fuera,
                hastaHoy);
    }

    /** Lo hecho de cada sesión del plan (las salidas extra no tienen sesión). */
    private static Map<String, Hecho> hechoPorSesion(List<SalidaRegistro> hechas, Map<String, SesionGenerada> sesiones,
                                                      PlanArchivo archivo, Map<String, String> zapatillas) {
        Map<String, SesionPlan> sesionesArchivo = new HashMap<>();
        archivo.sesiones().forEach(x -> sesionesArchivo.put(x.id(), x));
        Map<String, Hecho> res = new LinkedHashMap<>();
        for (SalidaRegistro s : ordenadas(hechas)) {
            if (s.idPlan() == null || !sesiones.containsKey(s.idPlan())) continue;
            Hecho previo = res.get(s.idPlan());
            double km = s.metros() / 1000.0 + (previo == null ? 0 : previo.km());
            double minutos = s.segundos() / 60.0 + (previo == null ? 0 : previo.minutos());
            Integer como = s.comoTermine() != null ? s.comoTermine() : previo == null ? null : previo.comoTermine();
            String detalle = previo == null ? null : previo.detalle();
            String zapatilla = s.idZapatilla() == null ? null : zapatillas.get(s.idZapatilla());
            if (s.detalle() != null || s.fcMedia() != null || zapatilla != null) {
                detalle = (detalle == null ? "" : detalle + "\n\n") + s.inicio().substring(0, 10)
                        + (zapatilla == null ? "" : "\nZapatilla: " + zapatilla)
                        + (s.fcMedia() == null ? "" : "\nFC media: " + s.fcMedia() + " ppm")
                        + (s.detalle() == null ? "" : "\n" + s.detalle().texto()
                        + contraElPlan(s.detalle(), sesionesArchivo.get(s.idPlan()), archivo));
            }
            res.put(s.idPlan(), new Hecho(km, minutos, como, detalle));
        }
        return res;
    }

    /** «Contra el plan:» y una línea por vuelta; vacío si el detalle no trae vueltas. */
    private static String contraElPlan(DetalleTcx detalle, SesionPlan sesion, PlanArchivo archivo) {
        List<String> lineas = VueltasContraPlan.lineas(detalle, sesion, VueltasContraPlan.zonasConRitmo(archivo));
        return lineas.isEmpty() ? "" : "\nContra el plan:\n  " + String.join("\n  ", lineas);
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
