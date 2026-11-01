package com.running.registro;

/** El archivo no se pudo leer como actividad de Mi Fitness; el mensaje está pensado para mostrarse al usuario. */
public class TcxInvalidoException extends Exception {
    public TcxInvalidoException(String mensaje) {
        super(mensaje);
    }

    public TcxInvalidoException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
