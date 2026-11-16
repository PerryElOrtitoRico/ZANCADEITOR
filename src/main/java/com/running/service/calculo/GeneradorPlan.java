package com.running.service.calculo;

import com.running.model.Distancia;
import com.running.model.Fase;
import com.running.model.Parametros;
import com.running.model.PlanGenerado;
import com.running.model.Salida;
import com.running.model.SemanaPlan;
import com.running.model.SesionGenerada;
import com.running.model.TipoSalida;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;

/** Une ciclo, carga, microciclo y menú en un plan completo. */
public final class GeneradorPlan {

    /** Un día de la semana con su salida elegida; el nivel de las de calidad se puede ajustar. */
    private static final class Casillero {
        final DiaPlan dia;
        TipoSalida tipo;
        int nivel;
        final boolean ajustable;
        /** Es la larga del domingo (no lo es el domingo previo a una carrera). */
        final boolean largo;
        /** Nivel que dejó la progresión; el ajuste de balance no se aleja más de MARGEN_BALANCE de él. */
        int nivelBase;

        Casillero(DiaPlan dia, TipoSalida tipo, int nivel, boolean ajustable, boolean largo) {
            this.dia = dia;
            this.largo = largo;
            this.tipo = tipo;
            this.nivel = nivel;
            this.nivelBase = nivel;
            this.ajustable = ajustable;
        }
    }

    private static final double TOLERANCIA = 1e-9;
    private static final double MINUTOS_MINIMOS_FUNDACION = 30;
    /** Una larga con velocidad o final rápido se usa si el día alcanza al menos esta fracción de su nivel más corto. */
    private static final double MARGEN_LARGA_ESPECIAL = 0.85;
    /** Un día suave con menos de esta fracción de la salida más corta no lleva salida. */
    private static final double FRACCION_OMITIR = 0.75;
    /** Niveles que el ajuste de balance puede mover la calidad respecto de su progresión. */
    private static final int MARGEN_BALANCE = 2;
    /** En una semana de recuperación la larga propia baja estos niveles. */
    private static final int BAJA_LARGA_RECUPERACION = 2;
    /** En el taper la larga propia es esta fracción del nivel máximo. */
    private static final double FRACCION_LARGA_TAPER = 0.6;

    /** Último nivel (sin recuperación) de la calidad de un día de la semana, para subirla de a uno. */
    private static final class Progreso {
        TipoSalida tipo;
        Fase fase;
        int nivel;
    }

    private GeneradorPlan() {}

    public static PlanGenerado generar(long cicloId, Parametros p, Tablas t, Integer ritmoZ2SegKm) {
        ResultadoCiclo ciclo = Ciclo.armar(p, t);
        int[] teoria = CargaSemanal.teoria(p, ciclo.semanas(), t);
        List<String> avisos = new ArrayList<>(ciclo.avisos());
        List<SemanaPlan> semanas = new ArrayList<>();

        NivelPlan nivelPlan = t.planes().get(p.distancia()).niveles().get(p.nivel());
        int semanasSinTaper = (int) ciclo.semanas().stream().filter(x -> x.fase() != Fase.TAPER).count();
        Map<DayOfWeek, Progreso> progresos = new EnumMap<>(DayOfWeek.class);
        int primeraDelPico = 0;
        for (Semana s : ciclo.semanas()) {
            if (s.fase() == Fase.PICO) {
                primeraDelPico = s.numero();
                break;
            }
        }
        for (int k = 0; k < ciclo.semanas().size(); k++) {
            Semana s = ciclo.semanas().get(k);
            List<DiaPlan> dias = Microciclo.repartir(s, teoria[k], p, t);
            boolean semanaCarrera = dias.stream().anyMatch(DiaPlan::carrera);
            Integer nivelLarga = semanaCarrera ? null : nivelLargaPropia(s, k, semanasSinTaper, nivelPlan, t);
            if (nivelLarga != null) dias = conLargaPropia(dias, nivelLarga, teoria[k], p, t, ritmoZ2SegKm);
            // Alineados con los días; null en la carrera y en los días que quedan sin salida.
            List<Casillero> porDia = new ArrayList<>();
            List<Casillero> casilleros = new ArrayList<>();
            for (DiaPlan d : dias) {
                Casillero c = d.carrera() ? null
                        : elegir(d, s, semanaCarrera, s.numero() - primeraDelPico, p, t, ritmoZ2SegKm, nivelLarga);
                porDia.add(c);
                if (c != null) casilleros.add(c);
            }
            // Con larga propia el domingo no absorbe el excedente de los otros días: sigue su tabla.
            if (nivelLarga == null) absorberExcedente(casilleros, t, ritmoZ2SegKm);
            progresar(casilleros, s, progresos, t);
            // Con pocos días (o en la semana de la carrera) el martes conserva siempre su calidad.
            boolean martesPuedeSerSuave = p.dias() >= 4 && !semanaCarrera;
            ajustarBalance(casilleros, t.balance().get(s.fase()), martesPuedeSerSuave, t, ritmoZ2SegKm);

            int previstas = (int) dias.stream().filter(d -> !d.carrera()).count();
            if (casilleros.size() < previstas) {
                avisos.add("Semana " + s.numero() + ": " + casilleros.size() + " sesiones en vez de " + previstas
                        + " (hay días con tan poca carga que no alcanzan para una salida).");
            }

            List<SesionGenerada> sesiones = new ArrayList<>();
            double planilla = 0;
            double baja = 0;
            for (int i = 0; i < dias.size(); i++) {
                DiaPlan d = dias.get(i);
                Casillero cas = porDia.get(i);
                Salida salida;
                if (d.carrera()) {
                    salida = new Salida(TipoSalida.CARRERA, 0, List.of(), 0, 0);
                } else if (cas == null) {
                    continue;
                } else {
                    salida = MenuSalidas.armar(cas.tipo, cas.nivel, t, ritmoZ2SegKm);
                    planilla += salida.minutos();
                    baja += salida.minutosBaja();
                }
                String id = "c" + cicloId + "-s" + s.numero() + "-" + d.fecha();
                sesiones.add(new SesionGenerada(id, d, salida));
            }
            double balance = planilla > 0 ? baja / planilla : 0;
            Rango rango = t.balance().get(s.fase());
            if (p.dias() >= 4 && planilla > 0 && fueraDeRango(balance, rango)) {
                avisos.add(String.format(Locale.ROOT,
                        "Semana %d: el balance estimado (%.0f %% en baja intensidad) queda fuera del rango de la fase (%.0f-%.0f %%).",
                        s.numero(), balance * 100, rango.min() * 100, rango.max() * 100));
            }
            semanas.add(new SemanaPlan(s, teoria[k], planilla, balance, List.copyOf(sesiones)));
        }
        return new PlanGenerado(p, List.copyOf(semanas), List.copyOf(avisos));
    }

    /**
     * Elige la salida de un día. Devuelve null si el día queda sin salida: un día no duro y no largo con menos de
     * tres cuartos de la salida más corta del menú (la carga es tan baja que no alcanza para salir a correr).
     */
    private static Casillero elegir(DiaPlan d, Semana s, boolean semanaCarrera, int indicePico, Parametros p,
                                    Tablas t, Integer ritmo, Integer nivelLarga) {
        DayOfWeek dow = d.fecha().getDayOfWeek();
        boolean previoCarrera = d.fecha().plusDays(1).equals(p.carrera());
        boolean calidad = d.duro() && !previoCarrera && (!semanaCarrera || dow == DayOfWeek.TUESDAY);
        boolean largo = d.largo() && !previoCarrera;
        TipoSalida tipo;
        if (calidad) {
            tipo = semanaCarrera ? TipoSalida.FARTLEK : tipoCalidad(s.fase(), p.distancia(), dow, t);
        } else if (previoCarrera) {
            // El día previo a la carrera es siempre una salida suave corta, aunque caiga en la semana anterior.
            tipo = fundacionORecuperacion(d.minutos());
        } else if (largo && nivelLarga != null) {
            // Larga propia: es LARGA en su nivel de la tabla, o su variante del pico con la duración más parecida.
            tipo = suave(d.minutos(), true, true, s, indicePico, p.distancia(), t, ritmo);
            if (tipo == TipoSalida.LARGA) return new Casillero(d, tipo, nivelLarga, false, true);
        } else {
            tipo = suave(d.minutos(), largo, false, s, indicePico, p.distancia(), t, ritmo);
            if (tipo == null) return null;
        }
        return new Casillero(d, tipo, MenuSalidas.nivelMasCercano(tipo, d.minutos(), t, ritmo), calidad, largo);
    }

    /**
     * Salida de un día sin calidad. El domingo es LARGA (en el pico de media y maratón alterna velocidad y final
     * rápido, salvo en recuperación). Si el día es más corto que la LARGA más corta, o una salida suave de otro día
     * es más larga que la FUNDACION más larga, se pasa a FUNDACION o a LARGA según cuál se acerque más.
     */
    private static TipoSalida suave(double minutos, boolean largo, boolean largaPropia, Semana s, int indicePico,
                                    Distancia distancia, Tablas t, Integer ritmo) {
        double maxFundacion = minutosDelNivel(TipoSalida.FUNDACION, true, t, ritmo);
        double minLarga = minutosDelNivel(TipoSalida.LARGA, false, t, ritmo);
        boolean cabeLarga = largaPropia || minutos >= (maxFundacion + minLarga) / 2;
        if (largo) {
            if (!cabeLarga) return fundacionORecuperacion(minutos);
            boolean mediaOMaraton = distancia == Distancia.MEDIA || distancia == Distancia.MARATON;
            // Con larga propia, la del taper lleva juego de velocidad (como en las grillas del libro).
            boolean taperConVelocidad = largaPropia && s.fase() == Fase.TAPER && mediaOMaraton;
            boolean alterna = s.fase() == Fase.PICO && !s.recuperacion() && mediaOMaraton;
            if (!alterna && !taperConVelocidad) return TipoSalida.LARGA;
            TipoSalida alternada = taperConVelocidad || indicePico % 2 == 0
                    ? TipoSalida.LARGA_VELOCIDAD : TipoSalida.LARGA_FINAL_RAPIDO;
            return minutos >= MARGEN_LARGA_ESPECIAL * minutosDelNivel(alternada, false, t, ritmo)
                    ? alternada : TipoSalida.LARGA;
        }
        if (cabeLarga) return TipoSalida.LARGA;
        double minimo = minutosDelNivel(TipoSalida.RECUPERACION, false, t, ritmo);
        return minutos < FRACCION_OMITIR * minimo ? null : fundacionORecuperacion(minutos);
    }

    /**
     * Nivel de la LARGA del domingo según la tabla del plan, o null si el plan no tiene larga propia. Sube parejo del
     * nivel inicial al máximo a lo largo de base y pico, baja en las semanas de recuperación y en el taper es una
     * fracción del máximo.
     */
    static Integer nivelLargaPropia(Semana s, int indice, int semanasSinTaper, NivelPlan n, Tablas t) {
        List<NivelSalida> largas = t.menu().get(TipoSalida.LARGA);
        if (n.largaMaxima() <= 0 || largas == null || largas.isEmpty()) return null;
        int maximo = Math.min(n.largaMaxima(), largas.size());
        int inicial = Math.max(1, Math.min(n.largaInicial(), maximo));
        int nivel;
        if (s.fase() == Fase.TAPER) {
            nivel = (int) Math.round(maximo * FRACCION_LARGA_TAPER);
        } else {
            double fraccion = semanasSinTaper > 1 ? (double) indice / (semanasSinTaper - 1) : 1;
            nivel = (int) Math.round(inicial + (maximo - inicial) * fraccion);
            if (s.recuperacion()) nivel -= BAJA_LARGA_RECUPERACION;
        }
        return Math.max(1, nivel);
    }

    /**
     * El domingo pasa a durar lo que su LARGA de la tabla y los demás días se reparten lo que queda de la carga de
     * la semana, en la misma proporción que tenían. Si no hay domingo largo (o es la víspera de la carrera) no cambia.
     */
    private static List<DiaPlan> conLargaPropia(List<DiaPlan> dias, int nivelLarga, int minutosSemana, Parametros p,
                                                Tablas t, Integer ritmo) {
        double otros = 0;
        boolean hayLargo = false;
        for (DiaPlan d : dias) {
            if (d.largo() && !d.fecha().plusDays(1).equals(p.carrera())) hayLargo = true;
            else otros += d.minutos();
        }
        if (!hayLargo) return dias;
        double larga = MenuSalidas.armar(TipoSalida.LARGA, nivelLarga, t, ritmo).minutos();
        double factor = otros > 0 ? Math.max(0, minutosSemana - larga) / otros : 0;
        List<DiaPlan> salida = new ArrayList<>();
        for (DiaPlan d : dias) {
            double minutos = d.largo() ? larga : d.minutos() * factor;
            salida.add(new DiaPlan(d.fecha(), minutos, d.duro(), d.largo(), d.carrera()));
        }
        return List.copyOf(salida);
    }

    /**
     * La calidad de cada día (martes, viernes) sube de a un nivel por semana dentro de la fase. El nivel que
     * corresponde a los minutos del día es el tope; al empezar una fase (o cambiar de tipo) arranca a mitad de ese
     * tope, y en recuperación baja uno sin cortar la progresión.
     */
    private static void progresar(List<Casillero> casilleros, Semana s, Map<DayOfWeek, Progreso> progresos, Tablas t) {
        for (Casillero c : casilleros) {
            if (!c.ajustable) continue;
            int tope = c.nivel;
            Progreso pr = progresos.computeIfAbsent(c.dia.fecha().getDayOfWeek(), d -> new Progreso());
            boolean sigue = pr.tipo == c.tipo && pr.fase == s.fase();
            int base = sigue ? pr.nivel : (tope + 1) / 2 - 1;
            int nivel = Math.max(1, Math.min(tope, s.recuperacion() ? (sigue ? base - 1 : base + 1) : base + 1));
            if (!existeNivel(c.tipo, nivel, t)) nivel = tope;
            c.nivel = nivel;
            c.nivelBase = nivel;
            if (!s.recuperacion() || !sigue) {
                pr.tipo = c.tipo;
                pr.fase = s.fase();
                pr.nivel = nivel;
            }
        }
    }

    private static boolean existeNivel(TipoSalida tipo, int nivel, Tablas t) {
        for (NivelSalida ns : t.menu().get(tipo)) {
            if (ns.nivel() == nivel) return true;
        }
        return false;
    }

    private static TipoSalida fundacionORecuperacion(double minutos) {
        return minutos < MINUTOS_MINIMOS_FUNDACION ? TipoSalida.RECUPERACION : TipoSalida.FUNDACION;
    }

    /** Minutos del nivel más corto (o más largo) de un tipo. */
    private static double minutosDelNivel(TipoSalida tipo, boolean maximo, Tablas t, Integer ritmo) {
        double elegido = maximo ? -1 : Double.MAX_VALUE;
        for (NivelSalida ns : t.menu().get(tipo)) {
            double m = MenuSalidas.armar(tipo, ns.nivel(), t, ritmo).minutos();
            elegido = maximo ? Math.max(elegido, m) : Math.min(elegido, m);
        }
        return elegido;
    }

    private static TipoSalida tipoCalidad(Fase fase, Distancia distancia, DayOfWeek dow, Tablas t) {
        for (ReglaCalidad r : t.calidad()) {
            if (r.fase() == fase && r.distancia() == distancia) {
                return dow == DayOfWeek.TUESDAY ? r.martes() : r.viernes();
            }
        }
        throw new IllegalArgumentException("No hay regla de calidad para " + fase + " " + distancia);
    }

    /**
     * Si el balance queda fuera del rango, sube o baja de a un nivel la calidad del viernes y luego la del martes
     * (como mucho un nivel respecto de su progresión) hasta entrar en rango o agotar niveles; si no entra, se queda con la combinación más cercana al rango.
     * Si con todos los niveles al mínimo todavía falta baja intensidad, el martes pasa a ser una salida suave (si se permite)
     * (una semana de pocos minutos no admite dos sesiones de calidad).
     */
    private static void ajustarBalance(List<Casillero> casilleros, Rango rango, boolean martesPuedeSerSuave, Tablas t, Integer ritmo) {
        List<Casillero> ajustables = new ArrayList<>();
        for (int i = casilleros.size() - 1; i >= 0; i--) {   // viernes antes que martes
            if (casilleros.get(i).ajustable) ajustables.add(casilleros.get(i));
        }
        double balance = balance(casilleros, t, ritmo);
        if (!fueraDeRango(balance, rango) || ajustables.isEmpty()) return;

        // Menos baja de lo debido: menos calidad (nivel abajo). Más baja de lo debido: más calidad (nivel arriba).
        int paso = balance < rango.min() ? -1 : 1;
        int[] mejor = niveles(ajustables);
        double mejorDistancia = distancia(balance, rango);
        for (Casillero c : ajustables) {
            while (fueraDeRango(balance, rango)) {
                Integer vecino = vecino(c, paso, t);
                if (vecino == null) break;
                c.nivel = vecino;
                balance = balance(casilleros, t, ritmo);
                if (distancia(balance, rango) < mejorDistancia) {
                    mejorDistancia = distancia(balance, rango);
                    mejor = niveles(ajustables);
                }
            }
            if (!fueraDeRango(balance, rango)) return;
        }
        for (int i = 0; i < ajustables.size(); i++) ajustables.get(i).nivel = mejor[i];

        if (martesPuedeSerSuave && paso < 0 && balance(casilleros, t, ritmo) < rango.min()) {
            Casillero martes = ajustables.get(ajustables.size() - 1);
            TipoSalida tipoPrevio = martes.tipo;
            int nivelPrevio = martes.nivel;
            double antes = distancia(balance(casilleros, t, ritmo), rango);
            martes.tipo = martes.dia.minutos() < MINUTOS_MINIMOS_FUNDACION ? TipoSalida.RECUPERACION : TipoSalida.FUNDACION;
            martes.nivel = MenuSalidas.nivelMasCercano(martes.tipo, martes.dia.minutos(), t, ritmo);
            if (distancia(balance(casilleros, t, ritmo), rango) >= antes) {
                martes.tipo = tipoPrevio;
                martes.nivel = nivelPrevio;
            }
        }
    }

    /**
     * Los días cuya parte supera el nivel más largo de su tipo (por ejemplo, la calidad de un nivel 3) pierden
     * minutos; ese excedente se suma al domingo, que es la salida con más margen.
     */
    private static void absorberExcedente(List<Casillero> casilleros, Tablas t, Integer ritmo) {
        Casillero domingo = null;
        double excedente = 0;
        for (Casillero c : casilleros) {
            if (c.largo) domingo = c;
            double maximo = minutosDelNivel(c.tipo, true, t, ritmo);
            excedente += Math.max(0, c.dia.minutos() - maximo);
        }
        if (domingo == null || excedente <= 0) return;
        domingo.nivel = MenuSalidas.nivelMasCercano(domingo.tipo, domingo.dia.minutos() + excedente, t, ritmo);
    }

    private static int[] niveles(List<Casillero> cs) {
        return cs.stream().mapToInt(c -> c.nivel).toArray();
    }

    private static Integer vecino(Casillero c, int paso, Tablas t) {
        int objetivo = c.nivel + paso;
        if (Math.abs(objetivo - c.nivelBase) > MARGEN_BALANCE) return null;
        for (NivelSalida ns : t.menu().get(c.tipo)) {
            if (ns.nivel() == objetivo) return objetivo;
        }
        return null;
    }

    private static double balance(List<Casillero> casilleros, Tablas t, Integer ritmo) {
        double minutos = 0;
        double baja = 0;
        for (Casillero c : casilleros) {
            Salida s = MenuSalidas.armar(c.tipo, c.nivel, t, ritmo);
            minutos += s.minutos();
            baja += s.minutosBaja();
        }
        return minutos > 0 ? baja / minutos : 0;
    }

    private static boolean fueraDeRango(double balance, Rango r) {
        return balance < r.min() - TOLERANCIA || balance > r.max() + TOLERANCIA;
    }

    private static double distancia(double balance, Rango r) {
        return balance < r.min() ? r.min() - balance : balance > r.max() ? balance - r.max() : 0;
    }
}
