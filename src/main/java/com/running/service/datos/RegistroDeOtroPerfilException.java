package com.running.service.datos;

/** El registro es de un ciclo de otro perfil: no se importa nada y se avisa a qué perfil pertenece. */
public final class RegistroDeOtroPerfilException extends RuntimeException {

    private final String nombrePerfil;

    public RegistroDeOtroPerfilException(String nombrePerfil) {
        super("Este registro es del perfil " + nombrePerfil + ": abrilo desde ese perfil.");
        this.nombrePerfil = nombrePerfil;
    }

    public String nombrePerfil() {
        return nombrePerfil;
    }
}
