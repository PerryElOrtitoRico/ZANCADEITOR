package com.running.app.logica;

import com.running.registro.JsonRunning;
import com.running.registro.RegistroArchivo;

import java.time.LocalDate;

/** El archivo {@code running-registro} que el celular le lleva a la PC. */
public final class Exportacion {

    private Exportacion() {
    }

    /** "running-registro-2026-11-01.json". */
    public static String nombreArchivo(LocalDate hoy) {
        return "running-registro-" + hoy + ".json";
    }

    /** El registro con el ciclo y la fecha y hora de exportación, para que la PC note si después le llega uno más viejo. */
    public static RegistroArchivo sellar(RegistroArchivo r, long cicloId, java.time.LocalDateTime ahora) {
        return new RegistroArchivo(r.formato(), r.version(), r.salidas(), r.anotaciones(), cicloId,
                ahora.truncatedTo(java.time.temporal.ChronoUnit.SECONDS).toString());
    }

    /** El texto del archivo: el mismo JSON que lee {@link JsonRunning#registroDeJson}. */
    public static String contenido(RegistroArchivo registro) {
        return JsonRunning.aJson(registro) + "\n";
    }
}
