package com.running.app.grabacion;

import java.util.List;

/**
 * Qué dice la voz mientras grabás: cada cuántos km y/o minutos (null = apagado) y qué datos, en el orden de
 * {@link Dato}; {@code cambioDeBloque} dice qué toca al empezar cada paso de la sesión.
 */
public record ConfigVoz(Double cadaKm, Integer cadaMinutos, List<Dato> datos, boolean cambioDeBloque) {

    public enum Dato {
        TIEMPO("Tiempo total"),
        DISTANCIA("Distancia total"),
        RITMO_MEDIO("Ritmo medio"),
        RITMO_ACTUAL("Ritmo actual (últimos 30 s)"),
        RITMO_VUELTA("Ritmo de la vuelta"),
        VELOCIDAD("Velocidad (km/h)"),
        FC("Frecuencia cardíaca");

        private final String texto;

        Dato(String texto) {
            this.texto = texto;
        }

        public String texto() {
            return texto;
        }
    }

    public static final double[] OPCIONES_KM = {0.5, 1, 2, 5};
    public static final int[] OPCIONES_MINUTOS = {1, 2, 5, 10, 15};

    public ConfigVoz {
        datos = datos == null ? List.of() : List.copyOf(datos);
    }

    public static ConfigVoz porDefecto() {
        return new ConfigVoz(1.0, null, List.of(Dato.TIEMPO, Dato.DISTANCIA, Dato.RITMO_VUELTA), true);
    }
}
