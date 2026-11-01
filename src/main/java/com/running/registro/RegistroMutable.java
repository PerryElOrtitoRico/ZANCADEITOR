package com.running.registro;

import java.util.ArrayList;
import java.util.List;

/** Operaciones sobre el registro: cada una devuelve un registro nuevo, sin modificar el original. */
public final class RegistroMutable {

    private RegistroMutable() {}

    /** Id de la salida cargada desde un TCX: así recargar el mismo archivo actualiza en vez de duplicar. */
    static String idDeActividad(ActividadTcx a) {
        return "act:" + a.id();
    }

    /**
     * Agrega la salida o, si ya hay una con el mismo id, la reemplaza. Al reemplazar, {@code idPlan},
     * {@code comoTermine} y {@code nota} que vengan nulos se conservan de la salida anterior.
     */
    public static RegistroArchivo guardar(RegistroArchivo registro, SalidaRegistro salida) {
        return guardar(registro, salida, false);
    }

    /**
     * Como {@link #guardar}, pero el {@code idPlan} nulo de la salida se respeta: la deja como extra aunque estuviera
     * vinculada a una sesión. Es lo que corresponde cuando se elige «Salida extra».
     */
    public static RegistroArchivo guardarDesvinculando(RegistroArchivo registro, SalidaRegistro salida) {
        return guardar(registro, salida, true);
    }

    private static RegistroArchivo guardar(RegistroArchivo registro, SalidaRegistro salida, boolean desvincular) {
        List<SalidaRegistro> salidas = new ArrayList<>(registro.salidas());
        for (int i = 0; i < salidas.size(); i++) {
            SalidaRegistro vieja = salidas.get(i);
            if (vieja.id().equals(salida.id())) {
                salidas.set(i, new SalidaRegistro(salida.id(),
                        desvincular || salida.idPlan() != null ? salida.idPlan() : vieja.idPlan(),
                        salida.inicio(), salida.segundos(), salida.metros(), salida.fcMedia(), salida.calorias(),
                        salida.pasos(),
                        salida.comoTermine() != null ? salida.comoTermine() : vieja.comoTermine(),
                        salida.nota() != null ? salida.nota() : vieja.nota(),
                        salida.origen(), salida.idActividad()));
                return new RegistroArchivo(registro.formato(), registro.version(), List.copyOf(salidas));
            }
        }
        salidas.add(salida);
        return new RegistroArchivo(registro.formato(), registro.version(), List.copyOf(salidas));
    }

    public static SalidaRegistro desdeTcx(ActividadTcx a, String idPlan, Integer comoTermine, String nota) {
        validarComoTermine(comoTermine);
        return new SalidaRegistro(idDeActividad(a), idPlan, a.inicio(), a.segundos(), a.metros(), a.fcMedia(),
                a.calorias(), a.pasos(), comoTermine, nota, "tcx", a.id());
    }

    public static SalidaRegistro manual(String uuid, String inicio, int segundos, int metros, String idPlan,
                                        Integer comoTermine, String nota) {
        if (uuid == null || uuid.isBlank()) {
            throw new IllegalArgumentException("Falta el identificador de la salida.");
        }
        if (inicio == null || inicio.isBlank()) {
            throw new IllegalArgumentException("Falta la fecha de la salida.");
        }
        if (segundos <= 0) {
            throw new IllegalArgumentException("El tiempo debe ser mayor que cero.");
        }
        if (metros <= 0) {
            throw new IllegalArgumentException("La distancia debe ser mayor que cero.");
        }
        validarComoTermine(comoTermine);
        return new SalidaRegistro(uuid, idPlan, inicio, segundos, metros, null, null, null, comoTermine, nota,
                "manual", null);
    }

    private static void validarComoTermine(Integer comoTermine) {
        if (comoTermine != null && (comoTermine < 1 || comoTermine > 5)) {
            throw new IllegalArgumentException("«Cómo terminé» debe estar entre 1 y 5.");
        }
    }
}
