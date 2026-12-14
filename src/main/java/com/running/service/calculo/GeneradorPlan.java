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
import com.running.model.TipoSemana;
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
    /** Km que una semana con 2 o 3 días puede pasarse de su volumen cuando el balance sube la calidad. */
    private static final double MARGEN_KM = 1.5;
    /** Si la planilla queda debajo de esta fracción de la teoría, se avisa (el menú no tiene salidas más largas). */
    private static final double MINIMO_TEORIA = 0.9;

    /** Último nivel de un tipo de calidad dentro de una fase, para subirlo de a uno. */
    private record Progreso(Fase fase, int nivel) {}

    /** Una salida elegida que el ajuste de balance puede mover. */
    private static final class Casillero {
        RolDia rol;
        TipoSalida tipo;
        int nivel;
        int nivelBase;
        /** Rodaje que se lleva los km que dejan las demás salidas: se recalcula cada vez que cambian. */
        boolean relleno;
        /** Niveles que se corre un rodaje de relleno respecto del de los km justos (-1, 0 o 1). */
        int ajuste;
        /**
         * Larga sin rodajes en su semana (2 días): se recalcula como relleno cuando la calidad baja, sin quedar por
         * debajo de esta (la de la calidad nominal; la larga es lo último que se recorta).
         */
        Casillero largaMinima;
        /** Semana de la ventana a la que pertenece (0 o 1). */
        int semana;
        /** Km por día y tipo de su semana (para el nivel de una calidad). */
        double porDia;
        TipoSemana tipoSemana;
        Fase fase;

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
    /** Km teóricos de cada semana de la ventana que se está armando (para recalcular los rodajes de relleno). */
    private double[] teoriaSemana;
    private final Map<Fase, Integer> semanasPorFase = new EnumMap<>(Fase.class);
    /** Tipo de la semana que se está armando (subida, descarga o taper). */
    private TipoSemana tipoSemana = TipoSemana.SUBIDA;
    /** Km por día de la primera semana de subida de la fase: de ahí sale el nivel de arranque de la calidad. */
    private double porDiaArranque;
    // Larga con 2 o 3 días: referencia del tramo y lo que se viene arrastrando de semana en semana
    /** Km de la primera subida del tramo y de cada salida suave de esa semana. */
    private double vRef;
    private double rodajeRef;
    /** Km de la larga y volumen de la semana anterior (para la descarga). */
    private double largaAnterior;
    private double vAnterior;
    /** Larga de la última subida: en el tramo siguiente la larga no baja de ahí. */
    private double ultimaLargaSubida;
    private double pisoLarga;
    /** Semana (del plan) de referencia de la larga del tramo y calidades ya puestas en el tramo (2 o 3 días). */
    private int indiceRef;
    private int calidadesTramo;

    /** Una semana de la ventana que se está armando. */
    private record SemanaVentana(int indice, Semana s, double teoria, int indiceFase, TipoSemana tipo) {}

    /** Lo que cambia al armar una ventana, para probar candidatos y volver atrás: todo campo que toque armarCon va acá. */
    private record Estado(Map<TipoSalida, Progreso> progresos, double largaAnterior, double vAnterior,
                          double ultimaLargaSubida, double rodajeRef, int calidadesTramo) {}

    /** Una ventana armada: calidades, rodajes y larga de cada semana, y su balance. */
    private record Armado(List<List<Casillero>> cal, List<List<Casillero>> rod, List<Casillero> larga, double balance) {}

    private GeneradorPlan(Parametros p, Tablas t, RitmosMcMillan r, PerfilVelocidad perfil) {
        this.p = p;
        this.t = t;
        this.r = r;
        this.perfil = perfil;
    }

    public static PlanGenerado generar(long cicloId, Parametros p, Tablas t, RitmosMcMillan r, PerfilVelocidad perfil) {
        return generar(cicloId, p, t, r, perfil, Escalon.CuentaInicial.NINGUNA);
    }

    /** {@code cuenta}: subidas seguidas y km de la semana anterior al inicio, para saber dónde cae la primera descarga. */
    public static PlanGenerado generar(long cicloId, Parametros p, Tablas t, RitmosMcMillan r, PerfilVelocidad perfil,
                                       Escalon.CuentaInicial cuenta) {
        return new GeneradorPlan(p, t, r, perfil).generar(cicloId, cuenta);
    }

    private PlanGenerado generar(long cicloId, Escalon.CuentaInicial cuenta) {
        ResultadoCiclo ciclo = Programa.armar(p);
        List<String> avisos = new ArrayList<>(ciclo.avisos());
        if (r.cargado() != null && ChronoUnit.DAYS.between(r.cargado(), p.inicio()) > DIAS_RITMOS_VIEJOS) {
            avisos.add("Tus ritmos de McMillan tienen más de 8 semanas: conviene actualizarlos.");
        }
        List<Semana> lista = ciclo.semanas();
        List<TipoSemana> tipos = Escalon.tipos(lista, t.escalon().semanasSubida(), cuenta.subidasSeguidas());
        double[] volumen = Escalon.volumenes(lista, tipos, this::teoria, t.escalon(), cuenta.kmSemanaAnterior());
        if (!tipos.isEmpty() && tipos.get(0) == TipoSemana.DESCARGA) {
            avisos.add("Semana 1: es de descarga porque venías de " + cuenta.subidasSeguidas() + " semanas subiendo.");
        }
        List<SemanaPlan> semanas = new ArrayList<>();
        for (int i = 0; i < lista.size(); ) {
            // Con 2 o 3 días las calidades van por ventanas de 2 semanas desde el inicio del tramo (de a pares, así que
            // la de 1 solo queda al final de un tramo impar); con 4 o más, de a una semana.
            int n = pocosDias() && i + 1 < lista.size() && lista.get(i + 1).fase() == lista.get(i).fase() ? 2 : 1;
            List<SemanaVentana> ventana = new ArrayList<>();
            for (int j = i; j < i + n; j++) {
                Semana s = lista.get(j);
                int indiceFase = semanasPorFase.merge(s.fase(), 1, Integer::sum) - 1;
                if (indiceFase == 0) {
                    // El nivel de la calidad sale de la primera semana de subida de la fase (o de la última, si no hay)
                    int a = j;
                    while (tipos.get(a) != TipoSemana.SUBIDA && a + 1 < lista.size() && lista.get(a + 1).fase() == s.fase()) a++;
                    porDiaArranque = porDia(lista.get(a), volumen[a], a - j);
                    calidadesTramo = 0;
                    if (pocosDias()) referenciaLarga(s.fase(), volumen[a], a - j);
                    indiceRef = a;
                }
                ventana.add(new SemanaVentana(j, s, volumen[j], indiceFase, tipos.get(j)));
            }
            List<List<SesionGenerada>> porSemana = armarVentana(cicloId, ventana, avisos);
            for (int w = 0; w < n; w++) {
                List<SesionGenerada> sesiones = porSemana.get(w);
                double km = 0;
                double minutos = 0;
                double baja = 0;
                for (SesionGenerada x : sesiones) {
                    km += x.salida().km();
                    minutos += x.salida().minutos();
                    baja += x.salida().minutosBaja();
                }
                SemanaVentana sv = ventana.get(w);
                if (km < MINIMO_TEORIA * sv.teoria()) {
                    avisos.add(String.format(Locale.ROOT,
                            "Semana %d: el plan queda en %.0f km y la teoría pide %.0f km (faltan salidas más largas en el menú).",
                            sv.s().numero(), km, sv.teoria()));
                }
                semanas.add(new SemanaPlan(sv.s(), sv.teoria(), km, minutos > 0 ? baja / minutos : 0,
                        List.copyOf(sesiones), sv.tipo()));
            }
            i += n;
        }
        return new PlanGenerado(p, List.copyOf(semanas), List.copyOf(avisos));
    }

    private double teoria(Fase f) {
        return t.multiplicadores().get(p.distancia()).get(p.nivel()).de(f) * Tablas.km(p.distancia());
    }

    /** Con 2 o 3 días la larga no es una fracción del volumen: se lleva el aumento, con tope en minutos. */
    private boolean pocosDias() {
        return p.dias() <= 3;
    }

    /**
     * Km por día para estimar el nivel de la calidad. Con 2 o 3 días sigue la cuenta de antes de la larga escalonada
     * (larga del 30-35 % o, con 3 días en 5K y 10K, sin larga) para que el nivel de arranque no cambie.
     */
    private double porDia(Semana s, double teoria, int indiceFase) {
        if (p.dias() == 3 && Tablas.GrupoDistancia.de(p.distancia()) == Tablas.GrupoDistancia.CORTA) return teoria / 3;
        return Math.max(0, teoria - km(larga(s, teoria, indiceFase))) / (p.dias() - 1);
    }

    /** Nivel de arranque de una calidad: la mitad del más cercano a los km del día de la primera subida de la fase. */
    private int nivelArranque(TipoSalida tipo) {
        return Math.max(1, (MenuSalidas.nivelMasCercanoKm(tipo, porDiaArranque, t, r, perfil) + 1) / 2);
    }

    /** Referencia del tramo: la primera subida, con su calidad de arranque; el resto se reparte entre sus suaves. */
    private void referenciaLarga(Fase fase, double v, int indiceFase) {
        List<TipoSalida> tipos = t.calidad(fase, p.distancia());
        TipoSalida tipo = tipos.get(calidadesTramo % tipos.size());
        int nivel = nivelArranque(tipo);
        vRef = v;
        rodajeRef = Math.max(0, v - armar(tipo, nivel).km()) / (p.dias() - 1);
        pisoLarga = ultimaLargaSubida;
    }

    /**
     * Larga con 2 o 3 días: en la subida, la salida suave de referencia más lo que el volumen pasó a la referencia (sin
     * bajar de la larga del tramo anterior); en la descarga y el taper, la anterior en proporción al volumen. Los
     * rodajes no bajan de 20' (la larga cede) y si no hay rodajes se lleva todo. Tope en minutos o, si no hay, en km.
     */
    private Casillero largaPocosDias(double v, double kmCalidad, int rodajes) {
        double objetivo;
        if (tipoSemana == TipoSemana.SUBIDA || largaAnterior <= 0) {
            objetivo = rodajeRef + (v - vRef);
            if (tipoSemana == TipoSemana.SUBIDA) objetivo = Math.max(objetivo, pisoLarga);
        } else {
            objetivo = largaAnterior * v / vAnterior;
        }
        double minimo = armar(TipoSalida.RECUPERACION, 1).km();
        objetivo = rodajes == 0 ? v - kmCalidad : Math.min(objetivo, v - kmCalidad - rodajes * minimo);
        Double topeMin = t.larga().topeMinutosPocosDias().get(p.distancia());
        Double topeKm = topeMin == null ? t.larga().topeKm().get(p.distancia()) : null;
        Casillero mejor = null;
        double mejorDif = Double.MAX_VALUE;
        for (TipoSalida tipo : List.of(TipoSalida.FUNDACION, TipoSalida.LARGA)) {
            for (NivelSalida ns : t.menu().get(tipo)) {
                Salida x = armar(tipo, ns.nivel());
                if (topeMin != null && x.minutos() > topeMin + TOLERANCIA) continue;
                if (topeKm != null && x.km() > topeKm + TOLERANCIA) continue;
                double dif = Math.abs(x.km() - objetivo);
                if (dif < mejorDif) {
                    mejorDif = dif;
                    mejor = new Casillero(RolDia.LARGA, tipo, ns.nivel());
                }
            }
        }
        return mejor != null ? mejor : new Casillero(RolDia.LARGA, TipoSalida.FUNDACION, 1);
    }

    /**
     * Arma una ventana. Con 4 días o más es una semana con 2 calidades. Con 2 o 3 días prueba 1 o 2 calidades (0 o 1 si
     * la ventana es de una semana) y se queda con la que deja el balance de la ventana más cerca del rango de la fase.
     * Si las dos entran en el rango, la de menos calidades (con 2 días casi siempre queda 1, como pide el diseño).
     */
    private List<List<SesionGenerada>> armarVentana(long cicloId, List<SemanaVentana> ventana, List<String> avisos) {
        Rango rango = t.balance().get(ventana.get(0).s().fase());
        int calidades = 2;
        if (pocosDias()) {
            Estado antes = estado();
            double mejor = Double.MAX_VALUE;
            for (int k = ventana.size() - 1; k <= ventana.size(); k++) {
                restaurar(antes);
                double d = distancia(armarCon(ventana, k, rango).balance(), rango);
                if (d < mejor - TOLERANCIA) {
                    mejor = d;
                    calidades = k;
                }
            }
            restaurar(antes);
        }
        Armado a = armarCon(ventana, calidades, rango);
        if (fueraDeRango(a.balance(), rango)) {
            for (SemanaVentana sv : ventana) {
                avisos.add(String.format(Locale.ROOT,
                        "Semana %d: el balance estimado (%.0f %% suave) queda fuera del rango de la fase (%.0f-%.0f %%).",
                        sv.s().numero(), a.balance() * 100, rango.min() * 100, rango.max() * 100));
            }
        }
        // Orden: calidad, rodaje, calidad, rodaje…, larga al final. Las calidades que el balance pasó a rodaje
        // conservan su lugar.
        List<List<SesionGenerada>> resultado = new ArrayList<>();
        for (int w = 0; w < ventana.size(); w++) {
            List<Casillero> cal = a.cal().get(w);
            List<Casillero> rod = a.rod().get(w);
            List<Casillero> orden = new ArrayList<>();
            int ic = 0;
            int ir = 0;
            while (ic < cal.size() || ir < rod.size()) {
                if (ic < cal.size()) orden.add(cal.get(ic++));
                if (ir < rod.size()) orden.add(rod.get(ir++));
            }
            orden.add(a.larga().get(w));
            Semana s = ventana.get(w).s();
            List<SesionGenerada> sesiones = new ArrayList<>();
            for (int i = 0; i < orden.size(); i++) {
                Casillero c = orden.get(i);
                sesiones.add(new SesionGenerada(id(cicloId, s, "d" + (i + 1)), new DiaPlan(i + 1, c.rol, null),
                        armar(c.tipo, c.nivel)));
            }
            resultado.add(sesiones);
        }
        return resultado;
    }

    private Estado estado() {
        return new Estado(new EnumMap<>(progresos), largaAnterior, vAnterior, ultimaLargaSubida, rodajeRef,
                calidadesTramo);
    }

    private void restaurar(Estado e) {
        progresos.clear();
        progresos.putAll(e.progresos());
        largaAnterior = e.largaAnterior();
        vAnterior = e.vAnterior();
        ultimaLargaSubida = e.ultimaLargaSubida();
        rodajeRef = e.rodajeRef();
        calidadesTramo = e.calidadesTramo();
    }

    /** Arma la ventana con {@code k} calidades: con 2 semanas, una por semana; con 1, en la segunda semana. */
    private Armado armarCon(List<SemanaVentana> ventana, int k, Rango rango) {
        int n = ventana.size();
        int[] porSemana = n == 2 ? new int[]{k - 1, 1} : new int[]{k};
        Fase fase = ventana.get(0).s().fase();
        List<TipoSalida> tipos = t.calidad(fase, p.distancia());
        List<List<Casillero>> calSem = new ArrayList<>();
        List<Casillero> cal = new ArrayList<>();
        boolean conRef = false;
        double kmCalidadVentana = 0;
        for (int w = 0; w < n; w++) {
            SemanaVentana sv = ventana.get(w);
            tipoSemana = sv.tipo();
            double porDia = porDia(sv.s(), sv.teoria(), sv.indiceFase());
            List<Casillero> cs = new ArrayList<>();
            for (int i = 0; i < porSemana[w]; i++) {
                // Con 2 o 3 días el tipo rota por calidades puestas en el tramo; con más, por semana
                TipoSalida tipo = pocosDias() ? tipos.get(calidadesTramo++ % tipos.size())
                        : tipos.get((sv.indiceFase() + i) % tipos.size());
                Casillero c = new Casillero(RolDia.CALIDAD, tipo, nivelCalidad(tipo, fase, porDia));
                c.semana = w;
                c.porDia = porDia;
                c.tipoSemana = tipoSemana;
                c.fase = fase;
                cs.add(c);
                kmCalidadVentana += km(c);
            }
            calSem.add(cs);
            cal.addAll(cs);
            conRef |= sv.indice() == indiceRef;
        }
        // Referencia de la larga: la calidad de la semana de referencia es la media de su ventana
        if (pocosDias() && conRef) rodajeRef = Math.max(0, vRef - kmCalidadVentana / n) / (p.dias() - 1);

        teoriaSemana = new double[n];
        List<List<Casillero>> rodSem = new ArrayList<>();
        List<Casillero> largas = new ArrayList<>();
        List<Casillero> todos = new ArrayList<>(cal);
        for (int w = 0; w < n; w++) {
            SemanaVentana sv = ventana.get(w);
            tipoSemana = sv.tipo();
            double teoria = sv.teoria();
            teoriaSemana[w] = teoria;
            double kmCalidad = calSem.get(w).stream().mapToDouble(this::km).sum();
            int rodajes = p.dias() - porSemana[w] - 1;
            Casillero larga;
            if (pocosDias()) {
                larga = largaPocosDias(teoria, kmCalidad, rodajes);
                largaAnterior = km(larga);
                if (tipoSemana == TipoSemana.SUBIDA) ultimaLargaSubida = largaAnterior;
                vAnterior = teoria;
            } else {
                larga = larga(sv.s(), teoria, sv.indiceFase());
            }
            larga.semana = w;
            if (pocosDias() && rodajes == 0) larga.largaMinima = new Casillero(larga.rol, larga.tipo, larga.nivel);
            double largaKm = km(larga);
            List<Casillero> rod = new ArrayList<>();
            for (int i = 0; i < rodajes; i++) {
                Casillero c = rodaje(Math.max(0, teoria - largaKm - kmCalidad) / rodajes);
                c.relleno = true;
                c.semana = w;
                rod.add(c);
            }
            rodSem.add(rod);
            largas.add(larga);
            todos.addAll(rod);
            todos.add(larga);
        }

        ajustarBalance(cal, todos, rango);
        if (fueraDeRango(balance(todos), rango)) cambiarTipoDeCalidad(cal, todos, tipos, fase, rango);
        if (fueraDeRango(balance(todos), rango)) probarRodajesVecinos(cal, todos, rango);
        double balance = balance(todos); // deja los rodajes de relleno con los km finales
        return new Armado(calSem, rodSem, largas, balance);
    }

    /** La larga de la semana. */
    private Casillero larga(Semana s, double teoria, int indiceFase) {
        ReglaLarga regla = t.larga();
        double maxKm = regla.maxFraccion() * teoria;
        Double topeKm = regla.topeKm().get(p.distancia());
        if (topeKm != null) maxKm = Math.min(maxKm, topeKm);
        double minKm = regla.minFraccion() * teoria;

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
     * Nivel de una calidad. Arranque: la mitad del nivel más cercano a los km del día de la primera subida de la fase.
     * BASE: fijo en el arranque. PICO: sube uno cada vez que el tipo aparece en una subida, hasta el último del menú.
     * En la descarga, uno menos sin avanzar. TAPER: arranca a la mitad del tope por km del día y sube sin pasarlo.
     */
    private int nivelCalidad(TipoSalida tipo, Fase fase, double km) {
        int nivel = nivelCalidadSinGuardar(tipo, fase, km, tipoSemana);
        guardarProgreso(tipo, fase, nivel, tipoSemana);
        return nivel;
    }

    /** La descarga no avanza la progresión. */
    private void guardarProgreso(TipoSalida tipo, Fase fase, int nivel, TipoSemana tipoSemana) {
        if (tipoSemana != TipoSemana.DESCARGA) progresos.put(tipo, new Progreso(fase, nivel));
    }

    /** El nivel que le tocaría a una calidad, sin avanzar su progresión. */
    private int nivelCalidadSinGuardar(TipoSalida tipo, Fase fase, double km, TipoSemana tipoSemana) {
        Progreso pr = progresos.get(tipo);
        boolean sigue = pr != null && pr.fase() == fase;
        if (fase == Fase.TAPER) {
            int tope = MenuSalidas.nivelMasCercanoKm(tipo, km, t, r, perfil);
            int base = sigue ? pr.nivel() : (tope + 1) / 2 - 1;
            return Math.max(1, Math.min(tope, base + 1));
        }
        int arranque = nivelArranque(tipo);
        int actual = fase == Fase.PICO && sigue ? pr.nivel() : arranque;
        if (tipoSemana == TipoSemana.DESCARGA) return Math.max(1, actual - 1);
        if (fase == Fase.BASE || !sigue) return arranque;
        int ultimo = t.menu().get(tipo).stream().mapToInt(NivelSalida::nivel).max().orElse(actual);
        return Math.min(ultimo, actual + 1);
    }

    /**
     * Si con su tipo la semana no entra en el balance de la fase (un Final rápido tiene poco tiempo intenso), prueba las
     * otras calidades de la fase en ese mismo día y se queda con la que deja el balance más cerca del rango.
     */
    private void cambiarTipoDeCalidad(List<Casillero> cal, List<Casillero> todos, List<TipoSalida> tipos, Fase fase,
                                      Rango rango) {
        for (Casillero c : cal) {
            if (c.rol != RolDia.CALIDAD || !fueraDeRango(balance(todos), rango)) continue;
            TipoSalida mejorTipo = c.tipo;
            int mejorNivel = c.nivel;
            double mejor = distancia(balance(todos), rango);
            TipoSalida original = c.tipo;
            int base = c.nivelBase;
            for (TipoSalida otro : tipos) {
                if (otro == original) continue;
                c.tipo = otro;
                c.nivel = nivelCalidadSinGuardar(otro, fase, c.porDia, c.tipoSemana);
                c.nivelBase = c.nivel;
                ajustarBalance(List.of(c), todos, rango);
                double d = distancia(balance(todos), rango);
                if (d < mejor) {
                    mejor = d;
                    mejorTipo = c.tipo;
                    mejorNivel = c.nivel;
                }
            }
            c.tipo = mejorTipo;
            c.nivel = mejorNivel;
            // En la BASE, si el tipo no cambió, el nivel de partida sigue siendo el de antes (no el ya ajustado)
            c.nivelBase = mejorTipo == original && fase == Fase.BASE ? base : mejorNivel;
            if (mejorTipo != original) guardarProgreso(mejorTipo, fase, mejorNivel, c.tipoSemana);
        }
    }

    private Casillero rodaje(double km) {
        double minutosFaciles = km * RitmosBloque.rango(2, TipoSalida.FUNDACION, r, perfil, t).medio() / 60.0;
        TipoSalida tipo = minutosFaciles < MINUTOS_MINIMOS_FUNDACION ? TipoSalida.RECUPERACION : TipoSalida.FUNDACION;
        return new Casillero(RolDia.RODAJE, tipo, MenuSalidas.nivelMasCercanoKm(tipo, km, t, r, perfil));
    }

    /**
     * Si el balance queda fuera del rango, mueve de a un nivel las calidades (la última primero, como mucho
     * MARGEN_BALANCE de su progresión) y se queda con la combinación más cercana. En la BASE (la calidad queda fija) y,
     * con 2 o 3 días, en la descarga no la sube sobre su nivel de partida; con 2 o 3 días tampoco deja que una semana
     * pase su volumen + MARGEN_KM. Con 4 días o más, si con dos calidades sigue faltando
     * tiempo suave, la segunda pasa a rodaje cuando eso acerca el balance al rango.
     */
    private void ajustarBalance(List<Casillero> cal, List<Casillero> todos, Rango rango) {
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
                boolean tope = pocosDias() && paso > 0;
                boolean fija = c.fase == Fase.BASE || (pocosDias() && c.tipoSemana == TipoSemana.DESCARGA);
                if (fija && objetivo > c.nivelBase) break;
                c.nivel = objetivo;
                balance = balance(todos);
                if (tope && kmSemana(todos, c.semana) > teoriaSemana[c.semana] + MARGEN_KM) {
                    c.nivel -= paso;
                    balance = balance(todos);
                    break;
                }
                if (distancia(balance, rango) < mejorDistancia) {
                    mejorDistancia = distancia(balance, rango);
                    mejor = niveles(cal);
                }
            }
        }
        if (fueraDeRango(balance, rango)) {
            for (int i = 0; i < cal.size(); i++) cal.get(i).nivel = mejor[i];
        }
        // Con 2 o 3 días no: la cantidad de calidades de la ventana ya sale de probar 1 y 2
        if (!pocosDias() && cal.size() == 2 && paso < 0 && balance(todos) < rango.min()) {
            Casillero segunda = cal.get(1);
            double antes = distancia(balance(todos), rango);
            Casillero rod = rodaje(segunda.porDia);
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


    private static String id(long cicloId, Semana s, String sufijo) {
        return "c" + cicloId + "-s" + s.numero() + "-" + sufijo;
    }

    private Salida armar(TipoSalida tipo, int nivel) {
        return MenuSalidas.armar(tipo, nivel, t, r, perfil);
    }

    /**
     * Los niveles saltan de a 5', así que a veces ninguna calidad entra en el rango con los rodajes de los km justos:
     * se prueban los rodajes un nivel abajo y uno arriba, reajustando la calidad, y queda lo más cercano al rango.
     */
    private void probarRodajesVecinos(List<Casillero> cal, List<Casillero> todos, Rango rango) {
        List<Casillero> rellenos = todos.stream().filter(c -> c.relleno).toList();
        if (rellenos.isEmpty()) return;
        List<Casillero> inicial = copias(cal);
        List<Casillero> mejor = copias(cal);
        int mejorAjuste = 0;
        double mejorDistancia = distancia(balance(todos), rango);
        for (int ajuste : new int[]{-1, 1}) {
            rellenos.forEach(c -> c.ajuste = ajuste);
            restaurar(cal, inicial);
            ajustarBalance(cal, todos, rango);
            double d = distancia(balance(todos), rango);
            if (d < mejorDistancia) {
                mejorDistancia = d;
                mejorAjuste = ajuste;
                mejor = copias(cal);
            }
        }
        int elegido = mejorAjuste;
        rellenos.forEach(c -> c.ajuste = elegido);
        restaurar(cal, mejor);
        balance(todos);
    }

    private static List<Casillero> copias(List<Casillero> cs) {
        return cs.stream().map(c -> {
            Casillero x = new Casillero(c.rol, c.tipo, c.nivel);
            x.nivelBase = c.nivelBase;
            return x;
        }).toList();
    }

    private static void restaurar(List<Casillero> cs, List<Casillero> copia) {
        for (int i = 0; i < cs.size(); i++) {
            cs.get(i).rol = copia.get(i).rol;
            cs.get(i).tipo = copia.get(i).tipo;
            cs.get(i).nivel = copia.get(i).nivel;
            cs.get(i).nivelBase = copia.get(i).nivelBase;
        }
    }

    private void rellenar(List<Casillero> cs) {
        for (int w = 0; w < teoriaSemana.length; w++) {
            int semana = w;
            for (Casillero c : cs) {
                if (c.largaMinima == null || c.semana != semana) continue;
                // Sin rodajes la larga se lleva lo que deja la calidad (largaPocosDias con 0 rodajes no usa el estado)
                double otras = cs.stream().filter(x -> x != c && x.semana == semana).mapToDouble(this::km).sum();
                Casillero nueva = largaPocosDias(teoriaSemana[w], otras, 0);
                if (km(nueva) < km(c.largaMinima)) nueva = c.largaMinima;
                c.tipo = nueva.tipo;
                c.nivel = nueva.nivel;
                c.nivelBase = nueva.nivel;
            }
            List<Casillero> rellenos = cs.stream().filter(c -> c.relleno && c.semana == semana).toList();
            if (rellenos.isEmpty()) continue;
            double resto = teoriaSemana[w] - cs.stream().filter(c -> !c.relleno && c.semana == semana)
                    .mapToDouble(this::km).sum();
            for (Casillero c : rellenos) {
                Casillero nuevo = rodaje(Math.max(0, resto) / rellenos.size());
                c.tipo = nuevo.tipo;
                c.nivel = existe(nuevo.tipo, nuevo.nivel + c.ajuste) ? nuevo.nivel + c.ajuste : nuevo.nivel;
                c.nivelBase = c.nivel;
            }
        }
    }

    private double kmSemana(List<Casillero> cs, int semana) {
        return cs.stream().filter(c -> c.semana == semana).mapToDouble(this::km).sum();
    }

    private double km(Casillero c) {
        return armar(c.tipo, c.nivel).km();
    }

    private boolean existe(TipoSalida tipo, int nivel) {
        return t.menu().get(tipo).stream().anyMatch(ns -> ns.nivel() == nivel);
    }

    /** El balance de la ventana; antes rehace los rodajes de relleno para que cada semana mantenga sus km. */
    private double balance(List<Casillero> cs) {
        rellenar(cs);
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
