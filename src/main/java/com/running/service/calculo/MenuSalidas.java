package com.running.service.calculo;

import com.running.model.Bloque;
import com.running.model.PerfilVelocidad;
import com.running.model.RangoRitmo;
import com.running.model.RitmosMcMillan;
import com.running.model.Salida;
import com.running.model.TipoSalida;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;

/** Arma las salidas del menú con los ritmos del corredor: minutos y km de cada bloque con el punto medio del rango. */
public final class MenuSalidas {

    private MenuSalidas() {}

    public static Salida armar(TipoSalida tipo, int nivel, Tablas t, RitmosMcMillan r, PerfilVelocidad p) {
        NivelSalida ns = buscar(tipo, nivel, t);
        List<RangoRitmo> ritmos = new ArrayList<>();
        List<RangoRitmo> pausas = new ArrayList<>();
        double minutos = 0;
        double km = 0;
        double baja = 0;
        for (Bloque b : ns.bloques()) {
            RangoRitmo rango = RitmosBloque.rango(b.zona(), tipo, r, p, t);
            ritmos.add(rango);
            double trabajoMin = b.minutos() != null ? b.minutos() : b.km() * rango.medio() / 60.0;
            double trabajoKm = b.km() != null ? b.km() : b.minutos() * 60.0 / rango.medio();
            double pausaMin = b.minutosPausa() != null ? b.minutosPausa() : 0;
            RangoRitmo pausa = b.zonaPausa() != null ? RitmosBloque.rango(b.zonaPausa(), tipo, r, p, t) : null;
            pausas.add(pausa);
            double pausaKm = pausa != null && pausaMin > 0 ? pausaMin * 60.0 / pausa.medio() : 0;
            minutos += b.repeticiones() * (trabajoMin + pausaMin);
            km += b.repeticiones() * (trabajoKm + pausaKm);
            baja += aporteBaja(b, trabajoMin, pausaMin);
        }
        return new Salida(tipo, nivel, ns.bloques(), List.copyOf(ritmos), java.util.Collections.unmodifiableList(pausas),
                minutos, km, baja);
    }

    /** El nivel cuyos km son los más cercanos a {@code km} (en un empate, el menor). */
    public static int nivelMasCercanoKm(TipoSalida tipo, double km, Tablas t, RitmosMcMillan r, PerfilVelocidad p) {
        int mejor = -1;
        double mejorDif = Double.MAX_VALUE;
        for (NivelSalida ns : niveles(tipo, t)) {
            double dif = Math.abs(armar(tipo, ns.nivel(), t, r, p).km() - km);
            if (dif < mejorDif || (dif == mejorDif && ns.nivel() < mejor)) {
                mejor = ns.nivel();
                mejorDif = dif;
            }
        }
        return mejor;
    }

    /** El nivel más largo con km ≤ {@code maxKm}; vacío si ni el más corto entra. */
    public static OptionalInt nivelHastaKm(TipoSalida tipo, double maxKm, Tablas t, RitmosMcMillan r, PerfilVelocidad p) {
        int mejor = -1;
        double mejorKm = -1;
        for (NivelSalida ns : niveles(tipo, t)) {
            double k = armar(tipo, ns.nivel(), t, r, p).km();
            if (k <= maxKm + 1e-9 && k > mejorKm) {
                mejor = ns.nivel();
                mejorKm = k;
            }
        }
        return mejor < 0 ? OptionalInt.empty() : OptionalInt.of(mejor);
    }

    private static List<NivelSalida> niveles(TipoSalida tipo, Tablas t) {
        List<NivelSalida> niveles = t.menu().get(tipo);
        if (niveles == null || niveles.isEmpty()) throw new IllegalArgumentException("No hay niveles para " + tipo);
        return niveles;
    }

    private static NivelSalida buscar(TipoSalida tipo, int nivel, Tablas t) {
        for (NivelSalida ns : niveles(tipo, t)) {
            if (ns.nivel() == nivel) return ns;
        }
        throw new IllegalArgumentException("No existe el nivel " + nivel + " de " + tipo);
    }

    /** Minutos en Z1/Z2. Un bloque con repeticiones en Z3 o más cuenta entero (pausas incluidas) como no suave. */
    private static double aporteBaja(Bloque b, double trabajo, double pausa) {
        if (b.zona() >= 3 && b.repeticiones() > 1) return 0;
        double baja = 0;
        if (b.zona() <= 2) baja += b.repeticiones() * trabajo;
        if (b.zonaPausa() != null && b.zonaPausa() <= 2) baja += b.repeticiones() * pausa;
        return baja;
    }
}
