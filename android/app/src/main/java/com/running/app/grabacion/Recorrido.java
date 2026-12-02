package com.running.app.grabacion;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Lo grabado de una salida: los puntos aceptados con su distancia y tiempo en movimiento acumulados, las pausas y las
 * vueltas (de 1 km, o una por paso de la guía si la sesión tiene bloques). Los puntos imprecisos y los saltos imposibles se descartan; en pausa no se suma nada y, al seguir,
 * el primer punto solo marca desde dónde se sigue.
 */
public final class Recorrido {

    static final float PRECISION_MAXIMA = 30;
    static final double VELOCIDAD_MAXIMA = 12; // m/s, unos 1:23 /km
    public static final int METROS_VUELTA = 1000;
    static final long VENTANA_RITMO_MS = 30_000;
    private static final double RADIO_TIERRA = 6_371_000;

    /** Un punto aceptado con lo acumulado hasta él. */
    public record Marca(PuntoGps punto, double metros, double segundos) {}

    /** Una vuelta: sus puntos, desde el primero hasta el que cerró la vuelta. {@code descanso}: fue una pausa de la guía. */
    public record Vuelta(List<Marca> marcas, double segundos, double metros, boolean descanso) {
        public Integer fcMedia() {
            double suma = 0;
            int n = 0;
            for (Marca m : marcas) {
                if (m.punto().fc() != null) {
                    suma += m.punto().fc();
                    n++;
                }
            }
            return n == 0 ? null : (int) Math.round(suma / n);
        }

        public Integer fcMaxima() {
            Integer max = null;
            for (Marca m : marcas) {
                Integer fc = m.punto().fc();
                if (fc != null && (max == null || fc > max)) max = fc;
            }
            return max;
        }
    }

    private final List<Marca> marcas = new ArrayList<>();
    /** Índices de {@link #marcas} donde termina cada vuelta cerrada (incluido). */
    private final List<Integer> finesDeVuelta = new ArrayList<>();
    /** Si cada vuelta cerrada fue de descanso (paralela a {@link #finesDeVuelta}). */
    private final List<Boolean> descansos = new ArrayList<>();
    private boolean porKm = true;
    private boolean enDescanso;
    private PuntoGps ultimo;
    private double metros;
    private double segundos;
    private boolean pausado;
    private boolean recienSeguido;

    /** Suma el punto si es bueno; devuelve true si lo aceptó. */
    public boolean agregar(PuntoGps p) {
        if (pausado || p.precision() > PRECISION_MAXIMA) return false;
        if (ultimo == null || recienSeguido) {
            if (ultimo != null && p.ms() <= ultimo.ms()) return false;
            recienSeguido = false;
            ultimo = p;
            marcas.add(new Marca(p, metros, segundos));
            return true;
        }
        double dt = (p.ms() - ultimo.ms()) / 1000.0;
        if (dt <= 0) return false;
        double d = distancia(ultimo, p);
        if (d / dt > VELOCIDAD_MAXIMA) return false;
        metros += d;
        segundos += dt;
        ultimo = p;
        marcas.add(new Marca(p, metros, segundos));
        int cerradas = finesDeVuelta.size();
        if (porKm && metros >= (cerradas + 1) * (double) METROS_VUELTA) {
            finesDeVuelta.add(marcas.size() - 1);
            descansos.add(false);
        }
        return true;
    }

    /** Las vueltas dejan de cortarse por km: las corta {@link #cortarVuelta} (la guía, al cambiar de paso). */
    public void cortarPorBloques() {
        porKm = false;
    }

    public boolean porKm() {
        return porKm;
    }

    /**
     * Cierra la vuelta en curso en el último punto, si tuvo tiempo en movimiento, y la que sigue es de descanso o no.
     */
    public void cortarVuelta(boolean descansoSiguiente) {
        int fin = marcas.size() - 1;
        double s0 = finesDeVuelta.isEmpty() ? 0 : marcas.get(finesDeVuelta.get(finesDeVuelta.size() - 1)).segundos();
        if (fin >= 0 && marcas.get(fin).segundos() > s0) {
            finesDeVuelta.add(fin);
            descansos.add(enDescanso);
        }
        enDescanso = descansoSiguiente;
    }

    public void pausar() {
        pausado = true;
    }

    public void seguir() {
        if (!pausado) return;
        pausado = false;
        recienSeguido = true;
    }

    public boolean pausado() {
        return pausado;
    }

    public double metros() {
        return metros;
    }

    /** Segundos en movimiento hasta el último punto. */
    public double segundos() {
        return segundos;
    }

    /** Segundos en movimiento a la hora {@code ahoraMs}: cuenta también lo que va desde el último punto, si no está en pausa. */
    public double segundos(long ahoraMs) {
        if (pausado || ultimo == null || recienSeguido) return segundos;
        return segundos + Math.max(0, ahoraMs - ultimo.ms()) / 1000.0;
    }

    public List<Marca> marcas() {
        return Collections.unmodifiableList(marcas);
    }

    public PuntoGps ultimo() {
        return ultimo;
    }

    public int vueltasCerradas() {
        return finesDeVuelta.size();
    }

    /** Las vueltas cerradas y, si quedó algo después, la última incompleta. */
    public List<Vuelta> vueltas() {
        List<Vuelta> res = new ArrayList<>();
        int desde = 0;
        double m0 = 0;
        double s0 = 0;
        for (int i = 0; i < finesDeVuelta.size(); i++) {
            int fin = finesDeVuelta.get(i);
            Marca f = marcas.get(fin);
            res.add(new Vuelta(List.copyOf(marcas.subList(desde, fin + 1)), f.segundos() - s0, f.metros() - m0,
                    descansos.get(i)));
            desde = fin + 1;
            m0 = f.metros();
            s0 = f.segundos();
        }
        if (desde < marcas.size()) {
            Marca f = marcas.get(marcas.size() - 1);
            if (f.segundos() - s0 > 0 || f.metros() - m0 > 0 || res.isEmpty()) {
                res.add(new Vuelta(List.copyOf(marcas.subList(desde, marcas.size())), f.segundos() - s0, f.metros() - m0,
                        enDescanso));
            } else {
                // Puntos sin avance después de la última vuelta (por ejemplo al seguir de una pausa): van a la anterior
                Vuelta prev = res.remove(res.size() - 1);
                List<Marca> todas = new ArrayList<>(prev.marcas());
                todas.addAll(marcas.subList(desde, marcas.size()));
                res.add(new Vuelta(List.copyOf(todas), prev.segundos(), prev.metros(), prev.descanso()));
            }
        }
        return res;
    }

    /** Ritmo (s/km) de los últimos 30 s en movimiento; null si no hay avance suficiente. */
    public Integer ritmoActual() {
        if (marcas.size() < 2) return null;
        Marca fin = marcas.get(marcas.size() - 1);
        Marca ini = fin;
        for (int i = marcas.size() - 2; i >= 0; i--) {
            ini = marcas.get(i);
            if (fin.segundos() - ini.segundos() >= VENTANA_RITMO_MS / 1000.0) break;
        }
        return ritmo(fin.segundos() - ini.segundos(), fin.metros() - ini.metros());
    }

    /**
     * Ritmo (s/km) de la vuelta en curso; en sus primeros 50 m, el de la vuelta recién cerrada (así el aviso de cada km
     * dice el ritmo de ese km). Null si todavía no avanzó.
     */
    public Integer ritmoVuelta() {
        if (marcas.isEmpty()) return null;
        Marca fin = marcas.get(marcas.size() - 1);
        int n = finesDeVuelta.size();
        if (n == 0) return ritmo(fin.segundos(), fin.metros());
        Marca ini = marcas.get(finesDeVuelta.get(n - 1));
        if (fin.metros() - ini.metros() < 50) {
            Marca antes = n >= 2 ? marcas.get(finesDeVuelta.get(n - 2)) : null;
            double m0 = antes == null ? 0 : antes.metros();
            double s0 = antes == null ? 0 : antes.segundos();
            return ritmo(ini.segundos() - s0, ini.metros() - m0);
        }
        return ritmo(fin.segundos() - ini.segundos(), fin.metros() - ini.metros());
    }

    /** Ritmo (s/km) de toda la salida; null si no avanzó. */
    public Integer ritmoMedio() {
        return ritmo(segundos, metros);
    }

    static Integer ritmo(double segundos, double metros) {
        if (metros < 20 || segundos <= 0) return null;
        return (int) Math.round(segundos * 1000 / metros);
    }

    /** Distancia en metros entre dos puntos (haversine). */
    static double distancia(PuntoGps a, PuntoGps b) {
        double f1 = Math.toRadians(a.lat());
        double f2 = Math.toRadians(b.lat());
        double df = f2 - f1;
        double dl = Math.toRadians(b.lon() - a.lon());
        double h = Math.sin(df / 2) * Math.sin(df / 2) + Math.cos(f1) * Math.cos(f2) * Math.sin(dl / 2) * Math.sin(dl / 2);
        return 2 * RADIO_TIERRA * Math.asin(Math.min(1, Math.sqrt(h)));
    }
}
