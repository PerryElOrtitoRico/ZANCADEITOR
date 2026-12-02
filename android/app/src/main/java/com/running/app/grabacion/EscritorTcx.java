package com.running.app.grabacion;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;

/**
 * Arma el TCX de una salida grabada: cada vuelta (por km o por paso de la guía) con todos sus puntos, como lo lee
 * {@code LectorTcx}. Las pausas de la guía van con {@code Intensity} Resting.
 */
public final class EscritorTcx {

    private EscritorTcx() {}

    /** @throws IllegalArgumentException si el recorrido no tiene puntos */
    public static byte[] escribir(Recorrido r) {
        List<Recorrido.Vuelta> vueltas = r.vueltas();
        if (vueltas.isEmpty()) throw new IllegalArgumentException("La salida no tiene puntos.");
        StringBuilder x = new StringBuilder(64 * 1024);
        x.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
                .append("<TrainingCenterDatabase xmlns=\"http://www.garmin.com/xmlschemas/TrainingCenterDatabase/v2\">\n")
                .append("<Activities><Activity Sport=\"Running\">\n")
                .append("<Id>").append(hora(vueltas.get(0).marcas().get(0).punto().ms())).append("</Id>\n");
        for (Recorrido.Vuelta v : vueltas) {
            x.append("<Lap StartTime=\"").append(hora(v.marcas().get(0).punto().ms())).append("\">\n")
                    .append("<TotalTimeSeconds>").append(num(v.segundos())).append("</TotalTimeSeconds>\n")
                    .append("<DistanceMeters>").append(num(v.metros())).append("</DistanceMeters>\n")
                    .append("<Calories>0</Calories>\n");
            Integer media = v.fcMedia();
            if (media != null) {
                x.append("<AverageHeartRateBpm><Value>").append(media).append("</Value></AverageHeartRateBpm>\n")
                        .append("<MaximumHeartRateBpm><Value>").append(v.fcMaxima()).append("</Value></MaximumHeartRateBpm>\n");
            }
            x.append("<Intensity>").append(v.descanso() ? "Resting" : "Active").append("</Intensity><TriggerMethod>")
                    .append(r.porKm() ? "Distance" : "Manual").append("</TriggerMethod>\n<Track>\n");
            for (Recorrido.Marca m : v.marcas()) {
                PuntoGps p = m.punto();
                x.append("<Trackpoint><Time>").append(hora(p.ms())).append("</Time>")
                        .append("<Position><LatitudeDegrees>").append(String.format(Locale.ROOT, "%.7f", p.lat()))
                        .append("</LatitudeDegrees><LongitudeDegrees>").append(String.format(Locale.ROOT, "%.7f", p.lon()))
                        .append("</LongitudeDegrees></Position>");
                if (p.altura() != null) x.append("<AltitudeMeters>").append(num(p.altura())).append("</AltitudeMeters>");
                x.append("<DistanceMeters>").append(num(m.metros())).append("</DistanceMeters>");
                if (p.fc() != null) x.append("<HeartRateBpm><Value>").append(p.fc()).append("</Value></HeartRateBpm>");
                x.append("</Trackpoint>\n");
            }
            x.append("</Track>\n</Lap>\n");
        }
        x.append("<Creator><Name>ZANCADEITOR</Name></Creator>\n</Activity></Activities>\n</TrainingCenterDatabase>\n");
        return x.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Hora en UTC, al milisegundo, como la escriben los relojes («2026-12-02T18:30:05.123Z»). */
    static String hora(long ms) {
        return Instant.ofEpochMilli(ms).truncatedTo(ChronoUnit.MILLIS).toString();
    }

    private static String num(double v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }
}
