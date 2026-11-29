package com.running.app.datos;

import java.util.List;

/** El buzón de archivos del Panel, como lo necesita la sincronización (así se prueba con uno falso). */
public interface Buzon {

    /** Sube el archivo; true si el Panel lo aceptó (2xx). */
    boolean subir(String nombre, String json);

    /** Manda un registro ({@code RegistroPanel} en JSON) a {@code POST /api/registros}; true si el Panel lo aceptó (2xx). */
    boolean publicar(String json);

    /** El contenido del archivo; null si no existe o hubo un error. */
    String bajar(String nombre);

    /** Los archivos cuyo nombre empieza con el prefijo, como {@code {nombre, actualizadoEn}}; vacía si hubo un error. */
    List<String[]> listar(String prefijo);
}
