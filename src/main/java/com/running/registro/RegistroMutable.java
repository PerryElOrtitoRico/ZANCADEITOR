package com.running.registro;

import java.util.ArrayList;
import java.util.List;

/** Operaciones sobre el registro: cada una devuelve un registro nuevo, sin modificar el original. */
public final class RegistroMutable {

    private RegistroMutable() {}

    private static RegistroArchivo conSalidas(RegistroArchivo registro, List<SalidaRegistro> salidas) {
        return new RegistroArchivo(registro.formato(), registro.version(), List.copyOf(salidas), registro.anotaciones());
    }

    /**
     * Guarda la anotación de una sesión: reemplaza la que tenga el mismo {@code idPlan} (no duplica). Una anotación
     * vacía (nada elegido y sin nota) quita la que hubiera.
     *
     * @throws IllegalArgumentException si falta el {@code idPlan} o un valor está fuera de su escala
     */
    public static RegistroArchivo anotar(RegistroArchivo registro, AnotacionSesion anotacion) {
        if (anotacion.idPlan() == null || anotacion.idPlan().isBlank()) {
            throw new IllegalArgumentException("Falta la sesión de la anotación.");
        }
        if (anotacion.comoLlegue() != null && (anotacion.comoLlegue() < 1 || anotacion.comoLlegue() > 6)) {
            throw new IllegalArgumentException("«Cómo empecé» debe estar entre 1 y 6.");
        }
        validarComoTermine(anotacion.comoTermine());
        List<AnotacionSesion> lista = new ArrayList<>();
        boolean puesta = false;
        for (AnotacionSesion a : registro.anotaciones()) {
            if (!a.idPlan().equals(anotacion.idPlan())) {
                lista.add(a);
            } else if (!puesta && !anotacion.estaVacia()) {
                lista.add(anotacion);
                puesta = true;
            }
        }
        if (!puesta && !anotacion.estaVacia()) lista.add(anotacion);
        return new RegistroArchivo(registro.formato(), registro.version(), registro.salidas(), List.copyOf(lista));
    }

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
                        salida.origen(), salida.idActividad(), null,
                        salida.detalle() != null ? salida.detalle() : vieja.detalle(),
                        salida.idZapatilla() != null ? salida.idZapatilla() : vieja.idZapatilla()));
                return conSalidas(registro, salidas);
            }
        }
        salidas.add(salida);
        return conSalidas(registro, salidas);
    }

    /**
     * Marca la salida como borrada. Sigue en el registro (con {@code borrada=true}) para que, al importarlo, la PC
     * también la elimine.
     *
     * @throws IllegalArgumentException si no hay una salida con ese id
     */
    public static RegistroArchivo borrar(RegistroArchivo registro, String id) {
        List<SalidaRegistro> salidas = new ArrayList<>(registro.salidas());
        for (int i = 0; i < salidas.size(); i++) {
            SalidaRegistro s = salidas.get(i);
            if (s.id().equals(id)) {
                salidas.set(i, new SalidaRegistro(s.id(), s.idPlan(), s.inicio(), s.segundos(), s.metros(),
                        s.fcMedia(), s.calorias(), s.pasos(), s.comoTermine(), s.nota(), s.origen(), s.idActividad(),
                        true, s.detalle(), s.idZapatilla()));
                return conSalidas(registro, salidas);
            }
        }
        throw new IllegalArgumentException("No se encontró la salida a borrar.");
    }

    /**
     * Reemplaza tal cual la salida que tiene el mismo id (sin conservar nada de la anterior, a diferencia de
     * {@link #guardar}): así una corrección puede dejar vacía la nota o desvincular la sesión.
     *
     * @throws IllegalArgumentException si no hay una salida con ese id
     */
    public static RegistroArchivo reemplazar(RegistroArchivo registro, SalidaRegistro salida) {
        List<SalidaRegistro> salidas = new ArrayList<>(registro.salidas());
        for (int i = 0; i < salidas.size(); i++) {
            if (salidas.get(i).id().equals(salida.id())) {
                salidas.set(i, salida);
                return conSalidas(registro, salidas);
            }
        }
        throw new IllegalArgumentException("No se encontró la salida a corregir.");
    }

    /**
     * La salida corregida a mano: mismo id, origen, FC, calorías, pasos e id de actividad que la original; cambian la
     * fecha, el tiempo, la distancia, la sesión, «cómo terminé» y la nota; el detalle del TCX se conserva. Si la fecha no cambia se conserva la hora.
     *
     * @param fecha AAAA-MM-DD
     */
    public static SalidaRegistro corregida(SalidaRegistro original, String fecha, int segundos, int metros,
                                           String idPlan, Integer comoTermine, String nota) {
        if (fecha == null || fecha.length() != 10) {
            throw new IllegalArgumentException("Falta la fecha de la salida.");
        }
        if (segundos <= 0) {
            throw new IllegalArgumentException("El tiempo debe ser mayor que cero.");
        }
        if (metros <= 0) {
            throw new IllegalArgumentException("La distancia debe ser mayor que cero.");
        }
        validarComoTermine(comoTermine);
        String inicio = original.inicio().startsWith(fecha) ? original.inicio() : fecha + "T00:00:00";
        return new SalidaRegistro(original.id(), idPlan, inicio, segundos, metros, original.fcMedia(),
                original.calorias(), original.pasos(), comoTermine, nota, original.origen(), original.idActividad(), null,
                original.detalle(), original.idZapatilla());
    }

    public static SalidaRegistro desdeTcx(ActividadTcx a, String idPlan, Integer comoTermine, String nota) {
        validarComoTermine(comoTermine);
        return new SalidaRegistro(idDeActividad(a), idPlan, a.inicio(), a.segundos(), a.metros(), a.fcMedia(),
                a.calorias(), a.pasos(), comoTermine, nota, "tcx", a.id(), null, a.detalle());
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

    /** Rango de FC media que se acepta al escribirla a mano. */
    public static final int FC_MINIMA = 30, FC_MAXIMA = 250;

    /**
     * La salida con otra FC media (null la deja sin dato): para cargarla a mano cuando el TCX no la trae (RunnerUp sin
     * sensor). Lo demás queda igual.
     */
    public static SalidaRegistro conFcMedia(SalidaRegistro s, Integer fcMedia) {
        if (fcMedia != null && (fcMedia < FC_MINIMA || fcMedia > FC_MAXIMA)) {
            throw new IllegalArgumentException("La FC media debe estar entre " + FC_MINIMA + " y " + FC_MAXIMA + " ppm.");
        }
        return new SalidaRegistro(s.id(), s.idPlan(), s.inicio(), s.segundos(), s.metros(), fcMedia, s.calorias(),
                s.pasos(), s.comoTermine(), s.nota(), s.origen(), s.idActividad(), s.borrada(), s.detalle(), s.idZapatilla());
    }

    /** La salida con otra zapatilla (null: sin zapatilla). Lo demás queda igual. */
    public static SalidaRegistro conZapatilla(SalidaRegistro s, String idZapatilla) {
        return new SalidaRegistro(s.id(), s.idPlan(), s.inicio(), s.segundos(), s.metros(), s.fcMedia(), s.calorias(),
                s.pasos(), s.comoTermine(), s.nota(), s.origen(), s.idActividad(), s.borrada(), s.detalle(), idZapatilla);
    }

    private static void validarComoTermine(Integer comoTermine) {
        if (comoTermine != null && (comoTermine < 1 || comoTermine > 5)) {
            throw new IllegalArgumentException("«Cómo terminé» debe estar entre 1 y 5.");
        }
    }
}
