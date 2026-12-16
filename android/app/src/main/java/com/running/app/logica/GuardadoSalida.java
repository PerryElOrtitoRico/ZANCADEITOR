package com.running.app.logica;

import com.running.registro.AnotacionSesion;
import com.running.registro.RegistroArchivo;
import com.running.registro.RegistroMutable;
import com.running.registro.SalidaRegistro;

/** Guarda una salida en el registro, después de comprobar que tiene sentido. */
public final class GuardadoSalida {

    private GuardadoSalida() {
    }

    /**
     * Devuelve un registro nuevo con la salida agregada (o actualizada, si ya había una con el mismo id: recargar el mismo
     * TCX no duplica). El registro original no se modifica.
     *
     * <p>Si la salida está vinculada a una sesión con anotación, el «cómo terminé» y la nota que la salida no traiga se
     * toman de la anotación; después la anotación queda con los valores de la salida, para no tener dos distintos.
     *
     * @throws IllegalArgumentException con un mensaje en español si la salida no es válida
     */
    public static RegistroArchivo guardar(RegistroArchivo registro, SalidaRegistro salida) {
        validar(salida);
        SalidaRegistro completa = conLaAnotacion(registro, salida);
        return sincronizar(RegistroMutable.guardar(registro, completa), completa.id());
    }

    /** Como {@link #guardar}, pero una salida sin {@code idPlan} queda como extra aunque ya estuviera vinculada. */
    public static RegistroArchivo guardarDesvinculando(RegistroArchivo registro, SalidaRegistro salida) {
        validar(salida);
        SalidaRegistro completa = conLaAnotacion(registro, salida);
        return sincronizar(RegistroMutable.guardarDesvinculando(registro, completa), completa.id());
    }

    /** Marca la salida como borrada: sigue en el registro para que la PC también la elimine al importarlo. */
    public static RegistroArchivo borrar(RegistroArchivo registro, String id) {
        return RegistroMutable.borrar(registro, id);
    }

    /**
     * Reemplaza la salida de ese id por la corregida (no crea otra). La corrección se valida como cualquier salida.
     *
     * @throws IllegalArgumentException con un mensaje en español si no es válida o si la salida ya no está
     */
    public static RegistroArchivo corregir(RegistroArchivo registro, SalidaRegistro corregida) {
        validar(corregida);
        return sincronizar(RegistroMutable.reemplazar(registro, corregida), corregida.id());
    }

    /**
     * Deja la salida de ese id con la zapatilla elegida tal cual, incluso «Sin zapatilla» (null): {@link #guardar}
     * conserva la anterior si la nueva no trae, que sirve al reimportar sin elegir pero no cuando se eligió.
     */
    public static RegistroArchivo conZapatilla(RegistroArchivo registro, String idSalida, String idZapatilla) {
        for (SalidaRegistro s : registro.salidas()) {
            if (s.id().equals(idSalida)) return RegistroMutable.reemplazar(registro, RegistroMutable.conZapatilla(s, idZapatilla));
        }
        throw new IllegalArgumentException("No se encontró la salida.");
    }

    /** La salida con el «cómo terminé» y la nota de la anotación de su sesión, donde ella no trae nada. */
    private static SalidaRegistro conLaAnotacion(RegistroArchivo registro, SalidaRegistro s) {
        AnotacionSesion a = s.idPlan() == null ? null : AnotacionesSesion.de(registro, s.idPlan());
        if (a == null || (s.comoTermine() != null && s.nota() != null)) return s;
        return new SalidaRegistro(s.id(), s.idPlan(), s.inicio(), s.segundos(), s.metros(), s.fcMedia(), s.calorias(),
                s.pasos(), s.comoTermine() != null ? s.comoTermine() : a.comoTermine(),
                s.nota() != null ? s.nota() : a.nota(), s.origen(), s.idActividad(), s.borrada(), s.detalle(), s.idZapatilla());
    }

    /** Deja la anotación de la sesión de esa salida con el «cómo terminé» y la nota con que quedó guardada. */
    private static RegistroArchivo sincronizar(RegistroArchivo registro, String idSalida) {
        for (SalidaRegistro s : registro.salidas()) {
            if (!s.id().equals(idSalida) || s.idPlan() == null) continue;
            AnotacionSesion a = AnotacionesSesion.de(registro, s.idPlan());
            return RegistroMutable.anotar(registro, new AnotacionSesion(s.idPlan(),
                    a == null ? null : a.comoLlegue(), s.comoTermine(), s.nota()));
        }
        return registro;
    }

    private static void validar(SalidaRegistro salida) {
        if (salida.id() == null || salida.id().isBlank()) throw new IllegalArgumentException("Falta el identificador de la salida.");
        if (salida.inicio() == null || salida.inicio().length() < 10) throw new IllegalArgumentException("Falta la fecha de la salida.");
        if (salida.segundos() <= 0) throw new IllegalArgumentException("El tiempo debe ser mayor que cero.");
        if (salida.metros() <= 0) throw new IllegalArgumentException("La distancia debe ser mayor que cero.");
        if (salida.comoTermine() != null && (salida.comoTermine() < 1 || salida.comoTermine() > 5)) {
            throw new IllegalArgumentException("«Cómo terminé» debe estar entre 1 y 5.");
        }
    }
}
