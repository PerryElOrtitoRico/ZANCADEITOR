package com.running.service.calculo;

import com.running.model.Fase;
import com.running.model.Parametros;
import com.running.model.PerfilVelocidad;
import com.running.model.PlanGenerado;
import com.running.model.RitmosMcMillan;
import com.running.model.Salida;
import com.running.model.SemanaPlan;
import com.running.model.SesionGenerada;
import com.running.model.TipoSalida;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalInt;

/** Arma el plan: bloques → semanas → volumen → larga, calidades y rodajes, con los ritmos del corredor. */
public final class GeneradorPlan {

    private static final double TOLERANCIA = 1e-9;
    /** Un rodaje de menos de estos minutos a ritmo fácil es de recuperación. */
    private static final double MINUTOS_MINIMOS_FUNDACION = 30;
    /** Niveles que el ajuste de balance puede mover la calidad respecto de su progresión. */
    private static final int MARGEN_BALANCE = 2;
    private static final int DIAS_RITMOS_VIEJOS = 56;
    private static final double[] MINUTOS_PREVIA = {25, 20};

    /** Último nivel de un tipo de calidad dentro de una fase, para subirlo de a uno. */
    private record Progreso(Fase fase, int nivel) {}

    /** Una salida elegida que el ajuste de balance puede mover. */
    private static final class Casillero {
        RolDia rol;
        TipoSalida tipo;
        int nivel;
        int nivelBase;

        Casillero(RolDia rol, TipoSalida tipo, int nivel) {
            this.rol = rol;
            this.tipo = tipo;
            this.nivel = nivel;
            this.nivelBase = nivel;
        }
    }

    private final Parametros p;
    private final Tablas t;
    private final RitmosMcMillan r;
    private final PerfilVelocidad perfil;
    private final Map<TipoSalida, Progreso> progresos = new EnumMap<>(TipoSalida.class);
    private final Map<Fase, Integer> semanasPorFase = new EnumMap<>(Fase.class);

    private GeneradorPlan(Parametros p, Tablas t, RitmosMcMillan r, PerfilVelocidad perfil) {
        this.p = p;
        this.t = t;
        this.r = r;
        this.perfil = perfil;
    }

    public static PlanGenerado generar(long cicloId, Parametros p, Tablas t, RitmosMcMillan r, PerfilVelocidad perfil) {
        return new GeneradorPlan(p, t, r, perfil).generar(cicloId);
    }

    private PlanGenerado generar(long cicloId) {
        ResultadoCiclo ciclo = Programa.armar(p);
        List<String> avisos = new ArrayList<>(ciclo.avisos());
        if (r.cargado() != null && ChronoUnit.DAYS.between(r.cargado(), p.inicio()) > DIAS_RITMOS_VIEJOS) {
            avisos.add("Tus ritmos de McMillan tienen más de 8 semanas: conviene actualizarlos.");
        }
        List<SemanaPlan> semanas = new ArrayList<>();
        for (Semana s : ciclo.semanas()) {
            int indiceFase = semanasPorFase.merge(s.fase(), 1, Integer::sum) - 1;
            List<SesionGenerada> sesiones = s.semanaCarrera()
                    ? semanaCarrera(cicloId, s)
                    : semanaNormal(cicloId, s, indiceFase, avisos);
            double km = 0;
            double minutos = 0;
            double baja = 0;
            for (SesionGenerada x : sesiones) {
                if (x.dia().rol() == RolDia.CARRERA) continue;
                km += x.salida().km();
                minutos += x.salida().minutos();
                baja += x.salida().minutosBaja();
            }
            double teoria = s.semanaCarrera() ? km : teoria(s.fase());
            semanas.add(new SemanaPlan(s, teoria, km, minutos > 0 ? baja / minutos : 0, List.copyOf(sesiones)));
        }
        return new PlanGenerado(p, List.copyOf(semanas), List.copyOf(avisos));
    }

    private double teoria(Fase f) {
        return t.multiplicadores().get(p.distancia()).get(p.nivel()).de(f) * Tablas.km(p.distancia());
    }

    private List<SesionGenerada> semanaNormal(long cicloId, Semana s, int indiceFase, List<String> avisos) {
        double teoria = teoria(s.fase());
        Casillero larga = larga(s, teoria, indiceFase);
        double largaKm = km(larga);
        int calidades = p.dias() >= 4 ? 2 : 1;
        int rodajes = p.dias() - 1 - calidades;
        double porDia = Math.max(0, teoria - largaKm) / (p.dias() - 1);

        List<TipoSalida> tipos = t.calidad(s.fase(), p.distancia());
        List<Casillero> cal = new ArrayList<>();
        for (int i = 0; i < calidades; i++) {
            TipoSalida tipo = tipos.get((indiceFase + i) % tipos.size());
            cal.add(new Casillero(RolDia.CALIDAD, tipo, nivelCalidad(tipo, s.fase(), porDia)));
        }
        double kmCalidad = cal.stream().mapToDouble(this::km).sum();
        List<Casillero> rod = new ArrayList<>();
        for (int i = 0; i < rodajes; i++) rod.add(rodaje(Math.max(0, teoria - largaKm - kmCalidad) / rodajes));

        List<Casillero> todos = new ArrayList<>(cal);
        todos.addAll(rod);
        todos.add(larga);
        Rango rango = t.balance().get(s.fase());
        ajustarBalance(cal, todos, rango, porDia);
        if (fueraDeRango(balance(todos), rango)) cambiarTipoDeCalidad(cal, todos, tipos, s.fase(), rango, porDia);
        double balance = balance(todos);
        if (fueraDeRango(balance, rango)) {
            avisos.add(String.format(Locale.ROOT,
                    "Semana %d: el balance estimado (%.0f %% suave) queda fuera del rango de la fase (%.0f-%.0f %%).",
                    s.numero(), balance * 100, rango.min() * 100, rango.max() * 100));
        }

        // Orden: calidad, rodaje, calidad, rodaje…, larga al final. Las calidades que el balance pasó a rodaje
        // conservan su lugar.
        List<Casillero> orden = new ArrayList<>();
        int ic = 0;
        int ir = 0;
        while (ic < cal.size() || ir < rod.size()) {
            if (ic < cal.size()) orden.add(cal.get(ic++));
            if (ir < rod.size()) orden.add(rod.get(ir++));
        }
        orden.add(larga);
        List<SesionGenerada> sesiones = new ArrayList<>();
        for (int i = 0; i < orden.size(); i++) {
            Casillero c = orden.get(i);
            sesiones.add(new SesionGenerada(id(cicloId, s, "d" + (i + 1)), new DiaPlan(i + 1, c.rol, null),
                    armar(c.tipo, c.nivel)));
        }
        return sesiones;
    }

    /** La larga de la semana, o un rodaje si está demasiado cerca de la carrera. */
    private Casillero larga(Semana s, double teoria, int indiceFase) {
        ReglaLarga regla = t.larga();
        double maxKm = regla.maxFraccion() * teoria;
        Double topeKm = regla.topeKm().get(p.distancia());
        if (topeKm != null) maxKm = Math.min(maxKm, topeKm);
        double minKm = regla.minFraccion() * teoria;

        LocalDate domingo = s.lunes().plusDays(6);
        int minimos = regla.diasMinimosAntesCarrera().getOrDefault(p.distancia(), 0);
        if (p.carrera().isAfter(domingo) && ChronoUnit.DAYS.between(domingo, p.carrera()) < minimos) {
            return new Casillero(RolDia.RODAJE, TipoSalida.FUNDACION, nivelHasta(TipoSalida.FUNDACION, maxKm));
        }

        boolean alterna = s.fase() == Fase.PICO && Tablas.GrupoDistancia.de(p.distancia()) == Tablas.GrupoDistancia.LARGA;
        List<TipoSalida> candidatos = new ArrayList<>();
        if (alterna && indiceFase % 2 == 1) candidatos.add(TipoSalida.LARGA_FINAL_RAPIDO);
        candidatos.add(TipoSalida.LARGA);
        for (TipoSalida tipo : candidatos) {
            OptionalInt nivel = nivelLarga(tipo, minKm, maxKm);
            if (nivel.isPresent()) return new Casillero(RolDia.LARGA, tipo, nivel.getAsInt());
        }
        return new Casillero(RolDia.LARGA, TipoSalida.FUNDACION, nivelHasta(TipoSalida.FUNDACION, maxKm));
    }

    /** El nivel más largo que entra en el máximo de km y en el tope de minutos de la distancia. */
    private OptionalInt nivelLarga(TipoSalida tipo, double minKm, double maxKm) {
        Double topeMin = t.larga().topeMinutos().get(p.distancia());
        int mejor = -1;
        double mejorKm = -1;
        for (NivelSalida ns : t.menu().get(tipo)) {
            Salida s = armar(tipo, ns.nivel());
            if (s.km() <= maxKm + TOLERANCIA && (topeMin == null || s.minutos() <= topeMin + TOLERANCIA) && s.km() > mejorKm) {
                mejor = ns.nivel();
                mejorKm = s.km();
            }
        }
        return mejor < 0 ? OptionalInt.empty() : OptionalInt.of(mejor);
    }

    private int nivelHasta(TipoSalida tipo, double maxKm) {
        return MenuSalidas.nivelHastaKm(tipo, maxKm, t, r, perfil).orElse(1);
    }

    /**
     * Nivel de una calidad: el tope es el más cercano a los km del día; arranca a la mitad del tope y sube uno por
     * semana dentro de la misma fase, sin pasarlo. En el taper nunca pasa de la mitad del tope.
     */
    private int nivelCalidad(TipoSalida tipo, Fase fase, double km) {
        int nivel = nivelCalidadSinGuardar(tipo, fase, km);
        progresos.put(tipo, new Progreso(fase, nivel));
        return nivel;
    }

    /** El nivel que le tocaría a una calidad, sin avanzar su progresión. */
    private int nivelCalidadSinGuardar(TipoSalida tipo, Fase fase, double km) {
        int tope = MenuSalidas.nivelMasCercanoKm(tipo, km, t, r, perfil);
        if (fase == Fase.TAPER) tope = Math.max(1, tope / 2);
        Progreso pr = progresos.get(tipo);
        boolean sigue = pr != null && pr.fase() == fase;
        int base = sigue ? pr.nivel() : (tope + 1) / 2 - 1;
        return Math.max(1, Math.min(tope, base + 1));
    }

    /**
     * Si con su tipo la semana no entra en el balance de la fase (un Final rápido tiene poco tiempo intenso), prueba las
     * otras calidades de la fase en ese mismo día y se queda con la que deja el balance más cerca del rango.
     */
    private void cambiarTipoDeCalidad(List<Casillero> cal, List<Casillero> todos, List<TipoSalida> tipos, Fase fase,
                                      Rango rango, double porDia) {
        for (Casillero c : cal) {
            if (c.rol != RolDia.CALIDAD || !fueraDeRango(balance(todos), rango)) continue;
            TipoSalida mejorTipo = c.tipo;
            int mejorNivel = c.nivel;
            double mejor = distancia(balance(todos), rango);
            TipoSalida original = c.tipo;
            for (TipoSalida otro : tipos) {
                if (otro == original) continue;
                c.tipo = otro;
                c.nivel = nivelCalidadSinGuardar(otro, fase, porDia);
                c.nivelBase = c.nivel;
                ajustarBalance(List.of(c), todos, rango, porDia);
                double d = distancia(balance(todos), rango);
                if (d < mejor) {
                    mejor = d;
                    mejorTipo = c.tipo;
                    mejorNivel = c.nivel;
                }
            }
            c.tipo = mejorTipo;
            c.nivel = mejorNivel;
            c.nivelBase = mejorNivel;
            if (mejorTipo != original) progresos.put(mejorTipo, new Progreso(fase, mejorNivel));
        }
    }

    private Casillero rodaje(double km) {
        double minutosFaciles = km * RitmosBloque.rango(2, TipoSalida.FUNDACION, r, perfil, t).medio() / 60.0;
        TipoSalida tipo = minutosFaciles < MINUTOS_MINIMOS_FUNDACION ? TipoSalida.RECUPERACION : TipoSalida.FUNDACION;
        return new Casillero(RolDia.RODAJE, tipo, MenuSalidas.nivelMasCercanoKm(tipo, km, t, r, perfil));
    }

    /**
     * Si el balance queda fuera del rango, mueve de a un nivel las calidades (la última primero, como mucho
     * MARGEN_BALANCE de su progresión) y se queda con la combinación más cercana. Si con dos calidades sigue faltando
     * tiempo suave, la segunda pasa a rodaje cuando eso acerca el balance al rango.
     */
    private void ajustarBalance(List<Casillero> cal, List<Casillero> todos, Rango rango, double porDia) {
        double balance = balance(todos);
        if (!fueraDeRango(balance, rango)) return;
        int paso = balance < rango.min() ? -1 : 1;
        int[] mejor = niveles(cal);
        double mejorDistancia = distancia(balance, rango);
        for (int i = cal.size() - 1; i >= 0 && fueraDeRango(balance, rango); i--) {
            Casillero c = cal.get(i);
            while (fueraDeRango(balance, rango)) {
                int objetivo = c.nivel + paso;
                if (Math.abs(objetivo - c.nivelBase) > MARGEN_BALANCE || !existe(c.tipo, objetivo)) break;
                c.nivel = objetivo;
                balance = balance(todos);
                if (distancia(balance, rango) < mejorDistancia) {
                    mejorDistancia = distancia(balance, rango);
                    mejor = niveles(cal);
                }
            }
        }
        if (fueraDeRango(balance, rango)) {
            for (int i = 0; i < cal.size(); i++) cal.get(i).nivel = mejor[i];
        }
        if (cal.size() == 2 && paso < 0 && balance(todos) < rango.min()) {
            Casillero segunda = cal.get(1);
            double antes = distancia(balance(todos), rango);
            Casillero rod = rodaje(porDia);
            RolDia rol = segunda.rol;
            TipoSalida tipo = segunda.tipo;
            int nivel = segunda.nivel;
            segunda.rol = rod.rol;
            segunda.tipo = rod.tipo;
            segunda.nivel = rod.nivel;
            if (distancia(balance(todos), rango) >= antes) {
                segunda.rol = rol;
                segunda.tipo = tipo;
                segunda.nivel = nivel;
            }
        }
    }

    private List<SesionGenerada> semanaCarrera(long cicloId, Semana s) {
        // Solo caben los días de esa semana que quedan antes de la carrera (una carrera el martes deja solo el lunes).
        int diasAntes = (int) ChronoUnit.DAYS.between(s.lunes(), p.carrera());
        int previas = Math.min(Math.min(2, p.dias() - 1), diasAntes);
        List<SesionGenerada> sesiones = new ArrayList<>();
        for (int i = 0; i < previas; i++) {
            double minutos = MINUTOS_PREVIA[previas == 1 ? 1 : i];
            int nivel = nivelPorMinutos(TipoSalida.RECUPERACION, minutos);
            sesiones.add(new SesionGenerada(id(cicloId, s, "d" + (i + 1)), new DiaPlan(i + 1, RolDia.PREVIA_CARRERA, null),
                    armar(TipoSalida.RECUPERACION, nivel)));
        }
        Salida carrera = new Salida(TipoSalida.CARRERA, 0, List.of(), List.of(), List.of(), 0, Tablas.km(p.distancia()), 0);
        sesiones.add(new SesionGenerada(id(cicloId, s, "carrera"), new DiaPlan(0, RolDia.CARRERA, p.carrera()), carrera));
        return sesiones;
    }

    private int nivelPorMinutos(TipoSalida tipo, double minutos) {
        int mejor = 1;
        double mejorDif = Double.MAX_VALUE;
        for (NivelSalida ns : t.menu().get(tipo)) {
            double dif = Math.abs(armar(tipo, ns.nivel()).minutos() - minutos);
            if (dif < mejorDif) {
                mejor = ns.nivel();
                mejorDif = dif;
            }
        }
        return mejor;
    }

    private static String id(long cicloId, Semana s, String sufijo) {
        return "c" + cicloId + "-s" + s.numero() + "-" + sufijo;
    }

    private Salida armar(TipoSalida tipo, int nivel) {
        return MenuSalidas.armar(tipo, nivel, t, r, perfil);
    }

    private double km(Casillero c) {
        return armar(c.tipo, c.nivel).km();
    }

    private boolean existe(TipoSalida tipo, int nivel) {
        return t.menu().get(tipo).stream().anyMatch(ns -> ns.nivel() == nivel);
    }

    private double balance(List<Casillero> cs) {
        double minutos = 0;
        double baja = 0;
        for (Casillero c : cs) {
            Salida s = armar(c.tipo, c.nivel);
            minutos += s.minutos();
            baja += s.minutosBaja();
        }
        return minutos > 0 ? baja / minutos : 0;
    }

    private static int[] niveles(List<Casillero> cs) {
        return cs.stream().mapToInt(c -> c.nivel).toArray();
    }

    private static boolean fueraDeRango(double balance, Rango r) {
        return balance < r.min() - TOLERANCIA || balance > r.max() + TOLERANCIA;
    }

    private static double distancia(double balance, Rango r) {
        return balance < r.min() ? r.min() - balance : balance > r.max() ? balance - r.max() : 0;
    }

}
