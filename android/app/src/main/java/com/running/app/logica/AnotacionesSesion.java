package com.running.app.logica;

import com.running.registro.AnotacionSesion;
import com.running.registro.RegistroArchivo;
import com.running.registro.RegistroMutable;

/** Lo anotado en la pantalla de una sesión: cómo empecé, cómo terminé y una nota. Nada modifica sus argumentos. */
public final class AnotacionesSesion {

    /** Largo máximo de la nota. */
    public static final int MAX_NOTA = 500;

    private AnotacionesSesion() {
    }

    /** La anotación de esa sesión; null si no hay. */
    public static AnotacionSesion de(RegistroArchivo registro, String idPlan) {
        for (AnotacionSesion a : registro.anotaciones()) {
            if (a.idPlan().equals(idPlan)) return a;
        }
        return null;
    }

    /**
     * Guarda lo que hay en pantalla para esa sesión: reemplaza la anotación anterior (no duplica) y, si no queda nada
     * anotado, la quita. Si no cambia nada devuelve el mismo registro, así abrir la pantalla no escribe.
     *
     * @throws IllegalArgumentException si la nota pasa de {@link #MAX_NOTA} caracteres o un valor no es de la escala
     */
    public static RegistroArchivo guardar(RegistroArchivo registro, String idPlan, Integer comoLlegue, Integer comoTermine,
                                          String nota) {
        String limpia = nota == null || nota.isBlank() ? null : nota.strip();
        if (limpia != null && limpia.length() > MAX_NOTA) {
            throw new IllegalArgumentException("La nota puede tener hasta " + MAX_NOTA + " caracteres.");
        }
        AnotacionSesion nueva = new AnotacionSesion(idPlan, comoLlegue, comoTermine, limpia);
        AnotacionSesion actual = de(registro, idPlan);
        if (actual == null ? nueva.estaVacia() : actual.equals(nueva)) return registro;
        return RegistroMutable.anotar(registro, nueva);
    }
}
