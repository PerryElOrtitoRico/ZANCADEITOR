package com.running.app.grabacion;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Arma el aviso periódico (cada N km y/o minutos) con los datos elegidos en {@link ConfigVoz}. */
public final class AvisosVoz {

    private final ConfigVoz config;
    private long kmDichos;
    private long minutosDichos;

    public AvisosVoz(ConfigVoz config) {
        this.config = config;
    }

    /**
     * El aviso si se cruzó un múltiplo de km o de minutos desde el último (uno solo si coinciden); null si no toca o si
     * no hay ningún dato elegido.
     */
    public String avanzar(Recorrido r, double segundos, Integer fc) {
        boolean toca = false;
        if (config.cadaKm() != null && config.cadaKm() > 0) {
            long n = (long) Math.floor(r.metros() / (config.cadaKm() * 1000));
            if (n > kmDichos) {
                kmDichos = n;
                toca = true;
            }
        }
        if (config.cadaMinutos() != null && config.cadaMinutos() > 0) {
            long n = (long) Math.floor(segundos / (config.cadaMinutos() * 60.0));
            if (n > minutosDichos) {
                minutosDichos = n;
                toca = true;
            }
        }
        return toca ? frase(r, segundos, fc) : null;
    }

    String frase(Recorrido r, double segundos, Integer fc) {
        List<String> partes = new ArrayList<>();
        for (ConfigVoz.Dato d : ConfigVoz.Dato.values()) {
            if (!config.datos().contains(d)) continue;
            String p = switch (d) {
                case TIEMPO -> Frases.tiempoDicho(segundos);
                case DISTANCIA -> Frases.distanciaDicha(r.metros());
                case RITMO_MEDIO -> ritmo("Ritmo medio", r.ritmoMedio());
                case RITMO_ACTUAL -> ritmo("Ritmo actual", r.ritmoActual());
                case RITMO_VUELTA -> ritmo("Ritmo de la vuelta", r.ritmoVuelta());
                case VELOCIDAD -> r.ritmoActual() == null ? null
                        : String.format(Locale.ROOT, "%.1f", 3600.0 / r.ritmoActual()).replace('.', ',')
                        + " kilómetros por hora";
                case FC -> fc == null ? null : "Pulso " + fc;
            };
            if (p != null) partes.add(p);
        }
        return partes.isEmpty() ? null : String.join(". ", partes);
    }

    private static String ritmo(String nombre, Integer segKm) {
        return segKm == null ? null : nombre + " " + Frases.ritmoDicho(segKm);
    }
}
