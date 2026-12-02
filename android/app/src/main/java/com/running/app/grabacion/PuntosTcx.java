package com.running.app.grabacion;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Lat/lon de los puntos de un TCX grabado por la app, para el mapa (solo lee los archivos que escribe la app). */
public final class PuntosTcx {

    private static final Pattern POSICION = Pattern.compile(
            "<LatitudeDegrees>([-0-9.]+)</LatitudeDegrees>\\s*<LongitudeDegrees>([-0-9.]+)</LongitudeDegrees>");

    private PuntosTcx() {}

    /** Cada punto como {lat, lon}, en orden. */
    public static List<double[]> leer(byte[] tcx) {
        List<double[]> res = new ArrayList<>();
        Matcher m = POSICION.matcher(new String(tcx, StandardCharsets.UTF_8));
        while (m.find()) {
            try {
                res.add(new double[]{Double.parseDouble(m.group(1)), Double.parseDouble(m.group(2))});
            } catch (NumberFormatException ignorada) {
                // número mal formado: se saltea el punto
            }
        }
        return res;
    }
}
