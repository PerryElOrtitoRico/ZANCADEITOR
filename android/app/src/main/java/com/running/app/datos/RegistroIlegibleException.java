package com.running.app.datos;

/**
 * El registro guardado no se pudo leer por algo que no es daño del contenido (error de lectura, o es de una versión más
 * nueva). No se aparta ni se pisa nada: quien lo atrapa tiene que avisar y no guardar encima.
 */
public class RegistroIlegibleException extends RuntimeException {

    public RegistroIlegibleException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
