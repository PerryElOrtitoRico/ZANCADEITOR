package com.running.panel;

import com.running.registro.AnotacionSesion;
import com.running.registro.DetalleSalida;
import com.running.registro.RegistroPanel;
import com.running.registro.SalidaPanel;
import com.running.registro.SalidaRegistro;
import com.running.registro.SesionPlan;
import com.running.service.analisis.Marca;
import panel.core.Registro;

/** Convierte una salida hecha en un registro del panel. No lanza nunca. */
public final class SalidaAPanel {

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
        RegistroPanel r = SalidaPanel.convertir(s, sesion, anotacion, dispositivo, ahoraMs);
        if (r == null) return omitida("sin tiempo o fecha válidos");
        Registro registro = new Registro(r.tipo(), r.fuente(), r.idEnFuente(), r.area(), r.fecha(), r.duracionMin(),
                r.resumen(), r.detalleJson(), r.esfuerzo(), r.metrica(), r.valor(), r.dispositivo(),
                r.actualizadoEn(), r.borrado());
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

    private static Resultado omitida(String motivo) {
        return new Resultado(null, motivo);
    }

    private static String ritmo(int segundosPorKm) {
        return DetalleSalida.ritmo(segundosPorKm);
    }

    /** 5.0 pasa a «5» y 21.1 queda «21.1», como la métrica del contrato. */
    private static String kmTexto(double km) {
        return km == Math.rint(km) ? Long.toString((long) km) : Double.toString(km);
    }
}
