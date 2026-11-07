package com.running.registro;

import java.util.List;

/**
 * Contenido del archivo {@code running-registro} que va del celular a la PC. {@code anotaciones} es opcional: lo
 * anotado por sesión del plan (cómo llegué, cómo terminé, notas); si falta vale lista vacía. {@code cicloId} y
 * {@code exportado} (fecha y hora local ISO) los pone el celular al exportar, para que la PC note un archivo más viejo
 * que el último importado; son opcionales (null en archivos viejos y en el registro guardado en el celular).
 */
public record RegistroArchivo(String formato, int version, List<SalidaRegistro> salidas,
                              List<AnotacionSesion> anotaciones, Long cicloId, String exportado) {
    public static final String FORMATO = "running-registro";
    public static final int VERSION = 1;

    public RegistroArchivo {
        if (anotaciones == null) anotaciones = List.of();
    }

    public RegistroArchivo(String formato, int version, List<SalidaRegistro> salidas,
                           List<AnotacionSesion> anotaciones) {
        this(formato, version, salidas, anotaciones, null, null);
    }

    /** Un registro sin anotaciones. */
    public RegistroArchivo(String formato, int version, List<SalidaRegistro> salidas) {
        this(formato, version, salidas, List.of());
    }

    /** Las salidas que no están borradas: las que se muestran y se analizan. */
    public List<SalidaRegistro> vigentes() {
        List<SalidaRegistro> res = new java.util.ArrayList<>();
        for (SalidaRegistro s : salidas) {
            if (!s.estaBorrada()) res.add(s);
        }
        return List.copyOf(res);
    }
}
