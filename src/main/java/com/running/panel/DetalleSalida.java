package com.running.panel;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.running.registro.AnotacionSesion;
import com.running.registro.SalidaRegistro;

/** Arma el {@code detalleJson} que va al Panel: lo que se muestra de una salida. Lógica pura. */
final class DetalleSalida {

    private DetalleSalida() {}

    /** Segundos por km como «m:ss» (7:39). Lo usan {@code resumen} y {@code detalle}. */
    static String ritmo(int segundosPorKm) {
        return segundosPorKm / 60 + ":" + String.format("%02d", segundosPorKm % 60);
    }

    /** «m:ss» si dura menos de 1 hora y «h:mm:ss» si dura 1 hora o más. */
    static String duracion(int segundos) {
        if (segundos >= 3600) {
            return (segundos / 3600) + ":" + String.format("%02d", (segundos % 3600) / 60) + ":" + String.format("%02d", segundos % 60);
        }
        return (segundos / 60) + ":" + String.format("%02d", segundos % 60);
    }

    /**
     * JSON con las claves, en este orden: {@code intervalos} (array vacío), {@code km}, {@code ritmo} (solo si
     * {@code metros > 0}), {@code duracion}, {@code fcMedia} (solo si no es null) y {@code comoLlegue} (solo si la
     * anotación y su {@code comoLlegue()} no son null).
     */
    static String detalle(SalidaRegistro s, AnotacionSesion anotacion) {
        JsonObject o = new JsonObject();
        o.add("intervalos", new JsonArray());
        o.addProperty("km", Math.round(s.metros() / 10.0) / 100.0);
        if (s.metros() > 0) {
            o.addProperty("ritmo", ritmo((int) Math.round(s.segundos() * 1000.0 / s.metros())));
        }
        o.addProperty("duracion", duracion(s.segundos()));
        if (s.fcMedia() != null) {
            o.addProperty("fcMedia", s.fcMedia());
        }
        if (anotacion != null && anotacion.comoLlegue() != null) {
            o.addProperty("comoLlegue", anotacion.comoLlegue());
        }
        return o.toString();
    }
}
