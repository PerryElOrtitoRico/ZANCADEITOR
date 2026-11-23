package com.running.service.calculo;

import com.running.model.PerfilVelocidad;
import com.running.model.RangoRitmo;
import com.running.model.RitmosMcMillan;
import com.running.model.TipoSalida;
import java.util.Map;

/** Traduce la zona de un bloque al rango de ritmo de McMillan, según {@link Tablas#ritmoZona()}. */
public final class RitmosBloque {

    private RitmosBloque() {}

    public static RangoRitmo rango(int zona, TipoSalida tipo, RitmosMcMillan r, PerfilVelocidad p, Tablas t) {
        RitmoZona regla = null;
        for (RitmoZona rz : t.ritmoZona()) {
            if (rz.zona() != zona) continue;
            if (rz.tipo() == tipo) {
                regla = rz;
                break;
            }
            if (rz.tipo() == null && regla == null) regla = rz;
        }
        if (regla == null) throw new IllegalArgumentException("No hay ritmo para la zona " + zona + ".");
        String clave = regla.clave();
        if (clave.startsWith("SPEED:")) {
            Map<Integer, RangoRitmo> speed = r.speed().get(p);
            int min = Integer.MAX_VALUE;
            int max = Integer.MIN_VALUE;
            for (String metros : clave.substring(6).split("\\+")) {
                RangoRitmo rr = speed == null ? null : speed.get(Integer.parseInt(metros));
                if (rr == null) throw new IllegalArgumentException("Falta el ritmo de " + metros + " m.");
                min = Math.min(min, rr.minSegKm());
                max = Math.max(max, rr.maxSegKm());
            }
            return new RangoRitmo(min, max);
        }
        RangoRitmo rr = r.entrenamiento().get(clave);
        if (rr == null) throw new IllegalArgumentException("Falta el ritmo " + clave + ".");
        return rr;
    }
}
