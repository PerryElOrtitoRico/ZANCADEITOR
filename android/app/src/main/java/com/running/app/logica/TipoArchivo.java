package com.running.app.logica;

import java.nio.charset.StandardCharsets;

/** Qué es un archivo recibido, según su contenido (el tipo y el nombre que informa Android no sirven: Mi Fitness comparte como sea). */
public enum TipoArchivo {
    PLAN, TCX, OTRO;

    private static final int MIRADA = 4096;

    public static TipoArchivo de(byte[] contenido) {
        if (contenido == null || contenido.length == 0) return OTRO;
        String cabeza = new String(contenido, 0, Math.min(contenido.length, MIRADA), StandardCharsets.UTF_8)
                .replace("﻿", "").stripLeading();
        if (cabeza.startsWith("{")) {
            return cabeza.contains("\"running-plan\"") ? PLAN : OTRO;
        }
        if (cabeza.startsWith("<") && cabeza.contains("<TrainingCenterDatabase")) return TCX;
        return OTRO;
    }
}
