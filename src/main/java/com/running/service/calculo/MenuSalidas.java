package com.running.service.calculo;

import com.running.model.Bloque;
import com.running.model.Salida;
import com.running.model.TipoSalida;
import java.util.ArrayList;
import java.util.List;

/** Arma las salidas del menú a partir de los niveles de {@link Tablas}. */
public final class MenuSalidas {

    /** Ritmo de referencia de Z2 (s/km) para pasar km a minutos cuando el usuario no cargó su ritmo. */
    static final int RITMO_REFERENCIA_SEG_KM = 420;

    private MenuSalidas() {}

    /**
     * Arma la salida de un tipo y nivel. Con ritmo de Z2 los bloques en km conservan el km y se calculan
     * sus minutos; sin ritmo se pasan a minutos con el ritmo de referencia.
     */
    public static Salida armar(TipoSalida tipo, int nivel, Tablas t, Integer ritmoZ2SegKm) {
        NivelSalida ns = buscar(tipo, nivel, t);
        double ritmo = ritmoZ2SegKm != null ? ritmoZ2SegKm : RITMO_REFERENCIA_SEG_KM;
        List<Bloque> bloques = new ArrayList<>();
        double minutos = 0;
        double baja = 0;
        for (Bloque b : ns.bloques()) {
            double trabajo = b.minutos() != null ? b.minutos() : b.km() * ritmo / 60.0;
            double pausa = b.minutosPausa() != null ? b.minutosPausa() : 0;
            double total = b.repeticiones() * (trabajo + pausa);
            minutos += total;
            baja += aporteBaja(b, trabajo, pausa);
            bloques.add(ritmoZ2SegKm == null && b.km() != null
                    ? new Bloque(b.zona(), trabajo, null, b.repeticiones(), b.zonaPausa(), b.minutosPausa())
                    : b);
        }
        return new Salida(tipo, nivel, List.copyOf(bloques), minutos, baja);
    }

    /** El nivel del tipo cuya duración total es la más cercana a {@code minutos} (en un empate, el menor). */
    public static int nivelMasCercano(TipoSalida tipo, double minutos, Tablas t, Integer ritmoZ2SegKm) {
        List<NivelSalida> niveles = t.menu().get(tipo);
        if (niveles == null || niveles.isEmpty()) {
            throw new IllegalArgumentException("No hay niveles para " + tipo);
        }
        int mejor = -1;
        double mejorDif = Double.MAX_VALUE;
        for (NivelSalida ns : niveles) {
            double dif = Math.abs(armar(tipo, ns.nivel(), t, ritmoZ2SegKm).minutos() - minutos);
            if (dif < mejorDif || (dif == mejorDif && ns.nivel() < mejor)) {
                mejor = ns.nivel();
                mejorDif = dif;
            }
        }
        return mejor;
    }

    private static NivelSalida buscar(TipoSalida tipo, int nivel, Tablas t) {
        List<NivelSalida> niveles = t.menu().get(tipo);
        if (niveles != null) {
            for (NivelSalida ns : niveles) {
                if (ns.nivel() == nivel) return ns;
            }
        }
        throw new IllegalArgumentException("No existe el nivel " + nivel + " de " + tipo);
    }

    /** Minutos en Z1/Z2. Un bloque con repeticiones en Z3 o más cuenta entero (pausas incluidas) como no bajo. */
    private static double aporteBaja(Bloque b, double trabajo, double pausa) {
        if (b.zona() >= 3 && b.repeticiones() > 1) return 0;
        double baja = 0;
        if (b.zona() <= 2) baja += b.repeticiones() * trabajo;
        if (b.zonaPausa() != null && b.zonaPausa() <= 2) baja += b.repeticiones() * pausa;
        return baja;
    }
}
