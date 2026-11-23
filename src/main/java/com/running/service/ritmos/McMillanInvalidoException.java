package com.running.service.ritmos;

/** El PDF no es de McMillan o le faltan datos; el mensaje está listo para mostrar. */
public class McMillanInvalidoException extends RuntimeException {
    public McMillanInvalidoException(String mensaje) {
        super(mensaje);
    }

    public McMillanInvalidoException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
