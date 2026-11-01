package com.running.app.logica;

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
     * @throws IllegalArgumentException con un mensaje en español si la salida no es válida
     */
    public static RegistroArchivo guardar(RegistroArchivo registro, SalidaRegistro salida) {
        validar(salida);
        return RegistroMutable.guardar(registro, salida);
    }

    /** Como {@link #guardar}, pero una salida sin {@code idPlan} queda como extra aunque ya estuviera vinculada. */
    public static RegistroArchivo guardarDesvinculando(RegistroArchivo registro, SalidaRegistro salida) {
        validar(salida);
        return RegistroMutable.guardarDesvinculando(registro, salida);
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
        return RegistroMutable.reemplazar(registro, corregida);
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
