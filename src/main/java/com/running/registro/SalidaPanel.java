package com.running.registro;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

/** Convierte una salida hecha en un registro del Panel. Lo usan la PC y el celular, así mandan lo mismo. */
public final class SalidaPanel {

    private static final List<String> TIPOS = List.of("RECUPERACION", "FUNDACION", "LARGA", "LARGA_FINAL_RAPIDO",
            "FINAL_RAPIDO", "TEMPO", "CRUCERO", "SERIES_CORTAS", "SERIES_LARGAS", "CARRERA");

    private SalidaPanel() {}

    /**
     * Una salida borrada da el mismo registro con {@code borrado=true}. No lanza nunca.
     *
     * @param sesion la sesión del plan a la que está vinculada la salida; null si es extra
     * @param anotacion la anotación de la sesión; su {@code comoLlegue} va en el detalle; null si no hay
     * @return el registro, o null si se omite (salida vacía, sin tiempo o con fecha inválida)
     */
    public static RegistroPanel convertir(SalidaRegistro s, SesionPlan sesion, AnotacionSesion anotacion,
                                          String dispositivo, long ahoraMs) {
        try {
            if (s == null || s.segundos() <= 0) return null;
            String fecha = fecha(s.inicio());
            if (fecha == null) return null;
            int minutos = Math.max(1, (int) Math.round(s.segundos() / 60.0));
            Integer esfuerzo = s.comoTermine() != null && s.comoTermine() >= 1 && s.comoTermine() <= 5
                    ? s.comoTermine() : null;
            return new RegistroPanel("esfuerzo", "running", "run:" + s.id(), "running", fecha, minutos,
                    resumen(s, sesion), DetalleSalida.detalle(s, anotacion), esfuerzo, null, null, dispositivo,
                    ahoraMs, s.estaBorrada());
        } catch (RuntimeException e) {
            return null;
        }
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
        if (s.metros() > 0) {
            texto += " · ritmo " + DetalleSalida.ritmo((int) Math.round(s.segundos() * 1000.0 / s.metros())) + " /km";
        }
        return s.fcMedia() == null ? texto : texto + " · FC " + s.fcMedia();
    }

    /** Un tipo que no es de los del plan se escribe «Salida». */
    private static String tipo(SesionPlan sesion) {
        if (sesion == null || sesion.tipo() == null || !TIPOS.contains(sesion.tipo())) return "Salida";
        return NombresTipo.de(sesion.tipo());
    }
}
