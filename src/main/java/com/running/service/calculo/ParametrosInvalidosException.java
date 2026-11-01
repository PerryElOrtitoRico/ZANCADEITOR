package com.running.service.calculo;

/** Los parámetros del plan no permiten armar un ciclo; el mensaje está pensado para mostrarse al usuario. */
public class ParametrosInvalidosException extends RuntimeException {
    public ParametrosInvalidosException(String mensaje) {
        super(mensaje);
    }
}
