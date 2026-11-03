package com.running.panel;

import com.running.model.TipoSalida;
import com.running.registro.AnotacionSesion;
import com.running.registro.SalidaRegistro;
import com.running.registro.SesionPlan;
import com.running.service.analisis.Marca;
import com.running.service.calculo.Textos;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import panel.core.Registro;

/** Convierte una salida hecha en un registro del panel. No lanza nunca. */
public final class SalidaAPanel {

    private static final String DETALLE = "{\"intervalos\":[]}";

    private SalidaAPanel() {}

    /** Exactamente uno de los dos es no nulo. */
    public record Resultado(Registro registro, String omitida) {}

    /**
     * Una salida borrada en el celular se convierte en el mismo registro con {@code borrado=true}: el panel la quita.
     *
     * @param sesion la sesión del plan a la que está vinculada la salida; null si es extra
     */
    public static Resultado convertir(SalidaRegistro salida, SesionPlan sesion, String dispositivo, long ahoraMs) {
        return convertir(salida, sesion, null, dispositivo, ahoraMs);
    }

    /**
     * Como {@link #convertir(SalidaRegistro, SesionPlan, String, long)}; si la sesión tiene anotado «cómo empecé», va
     * en {@code detalleJson} como {@code comoLlegue}. El {@code esfuerzo} sigue siendo «cómo terminé» de la salida.
     *
     * @param anotacion la anotación de la sesión; null si no hay
     */
    public static Resultado convertir(SalidaRegistro salida, SesionPlan sesion, AnotacionSesion anotacion,
                                      String dispositivo, long ahoraMs) {
        try {
            return convertirSeguro(salida, sesion, anotacion, dispositivo, ahoraMs);
        } catch (RuntimeException e) {
            return omitida("error inesperado");
        }
    }

    private static Resultado convertirSeguro(SalidaRegistro s, SesionPlan sesion, AnotacionSesion anotacion,
                                             String dispositivo, long ahoraMs) {
        if (s == null) return omitida("salida vacía");
        if (s.segundos() <= 0) return omitida("sin tiempo");
        String fecha = fecha(s.inicio());
        if (fecha == null) return omitida("fecha inválida");
        int minutos = Math.max(1, (int) Math.round(s.segundos() / 60.0));
        Integer esfuerzo = s.comoTermine() != null && s.comoTermine() >= 1 && s.comoTermine() <= 5
                ? s.comoTermine() : null;
        Registro registro = new Registro("esfuerzo", "running", "run:" + s.id(), "running", fecha, minutos,
                resumen(s, sesion), detalle(anotacion), esfuerzo, null, null, dispositivo, ahoraMs, s.estaBorrada());
        var errores = registro.errores();
        if (!errores.isEmpty()) return omitida(String.join("; ", errores));
        return new Resultado(registro, null);
    }

    /** Resultado de ritmo de una mejor marca: segundos por km en la distancia de la marca. */
    public static Registro resultadoRitmo(Marca marca, String dispositivo, long ahoraMs) {
        String km = kmTexto(marca.km());
        return new Registro("resultado", "running", "ritmo:" + km + ":" + marca.idSalida(), "running", marca.fecha(),
                null, "Mejor ritmo en " + km + " km: " + ritmo(marca.ritmoSegKm()) + " /km", null, null,
                "ritmo:" + km, (double) marca.ritmoSegKm(), dispositivo, ahoraMs, false);
    }

    private static String detalle(AnotacionSesion anotacion) {
        if (anotacion == null || anotacion.comoLlegue() == null) return DETALLE;
        return "{\"intervalos\":[],\"comoLlegue\":" + anotacion.comoLlegue() + "}";
    }

    private static Resultado omitida(String motivo) {
        return new Resultado(null, motivo);
    }

    /** AAAA-MM-DD del inicio; null si no es una fecha. */
    private static String fecha(String inicio) {
        try {
            String dia = inicio.substring(0, 10);
            return LocalDate.parse(dia).toString().equals(dia) ? dia : null;
        } catch (DateTimeParseException | IndexOutOfBoundsException | NullPointerException e) {
            return null;
        }
    }

    private static String resumen(SalidaRegistro s, SesionPlan sesion) {
        String texto = tipo(sesion) + " · " + String.format(Locale.forLanguageTag("es-AR"), "%.2f", s.metros() / 1000.0)
                + " km";
        if (s.metros() <= 0) return texto;
        return texto + " · ritmo " + ritmo((int) Math.round(s.segundos() * 1000.0 / s.metros())) + " /km";
    }

    private static String tipo(SesionPlan sesion) {
        if (sesion == null || sesion.tipo() == null) return "Salida";
        try {
            return Textos.nombre(TipoSalida.valueOf(sesion.tipo()));
        } catch (IllegalArgumentException e) {
            return "Salida";
        }
    }

    private static String ritmo(int segundosPorKm) {
        return segundosPorKm / 60 + ":" + String.format("%02d", segundosPorKm % 60);
    }

    /** 5.0 pasa a «5» y 21.1 queda «21.1», como la métrica del contrato. */
    private static String kmTexto(double km) {
        return km == Math.rint(km) ? Long.toString((long) km) : Double.toString(km);
    }
}
