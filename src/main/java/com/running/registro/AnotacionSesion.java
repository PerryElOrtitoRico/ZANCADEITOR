package com.running.registro;

/**
 * Lo anotado de una sesión del plan: cómo llegó (1 a 6, {@link EscalaLlegada}), cómo terminó (1 a 5,
 * {@link EscalaFinal}) y una nota. Cualquiera de los tres puede ser null (sin anotar).
 */
public record AnotacionSesion(String idPlan, Integer comoLlegue, Integer comoTermine, String nota) {

    /** true si no hay nada anotado. */
    public boolean estaVacia() {
        return comoLlegue == null && comoTermine == null && (nota == null || nota.isBlank());
    }
}
