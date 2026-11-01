package com.running.registro;

import java.util.List;

/** Contenido del archivo {@code running-registro} que va del celular a la PC. */
public record RegistroArchivo(String formato, int version, List<SalidaRegistro> salidas) {
    public static final String FORMATO = "running-registro";
    public static final int VERSION = 1;
}
