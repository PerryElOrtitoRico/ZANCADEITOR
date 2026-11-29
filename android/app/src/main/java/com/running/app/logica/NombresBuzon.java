package com.running.app.logica;

/** Nombres de los archivos que el celular y la PC se pasan por el buzón del Panel. Lógica pura. */
public final class NombresBuzon {

    public static final String PREFIJO_REGISTRO = "zancadeitor-registro-";
    public static final String PREFIJO_PLAN = "zancadeitor-plan-";

    private NombresBuzon() {}

    /** {@code zancadeitor-registro-<cicloId>}. */
    public static String registro(long cicloId) {
        return PREFIJO_REGISTRO + cicloId;
    }

    /** {@code zancadeitor-plan-<cicloId>}. */
    public static String plan(long cicloId) {
        return PREFIJO_PLAN + cicloId;
    }

    /**
     * El ciclo de un nombre de plan ({@code zancadeitor-plan-<cicloId>}); null si no es un plan: otro prefijo, sin
     * número, número con letras o con signo, o vacío.
     */
    public static Long cicloDePlan(String nombre) {
        if (nombre == null || !nombre.startsWith(PREFIJO_PLAN)) return null;
        String resto = nombre.substring(PREFIJO_PLAN.length());
        if (resto.isEmpty()) return null;
        for (int i = 0; i < resto.length(); i++) {
            char c = resto.charAt(i);
            if (c < '0' || c > '9') return null;
        }
        try {
            return Long.parseLong(resto);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
