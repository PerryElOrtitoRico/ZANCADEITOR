package com.running.registro;

import java.util.List;

/** Contenido del archivo {@code running-registro} que va del celular a la PC. */
public record RegistroArchivo(String formato, int version, List<SalidaRegistro> salidas) {
    public static final String FORMATO = "running-registro";
    public static final int VERSION = 1;

    /** Las salidas que no están borradas: las que se muestran y se analizan. */
    public List<SalidaRegistro> vigentes() {
        List<SalidaRegistro> res = new java.util.ArrayList<>();
        for (SalidaRegistro s : salidas) {
            if (!s.estaBorrada()) res.add(s);
        }
        return List.copyOf(res);
    }
}
