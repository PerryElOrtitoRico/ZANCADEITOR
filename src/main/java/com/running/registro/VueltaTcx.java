package com.running.registro;

/**
 * Una vuelta (Lap) del TCX. {@code inicio} es la hora local ISO (null si el TCX no la trae); {@code intensidad} es la
 * del TCX ({@code Active} o {@code Resting}). Subida y bajada en metros, cadencia en pasos por minuto; lo que el TCX
 * no trae queda en null.
 */
public record VueltaTcx(String inicio, int segundos, int metros, String intensidad, Integer fcMedia, Integer fcMax,
                        Integer cadencia, Integer subida, Integer bajada) {
}
