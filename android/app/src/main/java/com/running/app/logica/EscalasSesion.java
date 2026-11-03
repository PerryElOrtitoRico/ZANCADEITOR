package com.running.app.logica;

import com.running.registro.EscalaFinal;
import com.running.registro.EscalaLlegada;

import java.util.ArrayList;
import java.util.List;

/**
 * Las escalas «Cómo empecé» ({@link EscalaLlegada}, 6 a 1) y «Cómo terminé» ({@link EscalaFinal}, 1 a 5) como opciones de
 * un desplegable: la posición 0 es «sin anotar» y las siguientes siguen el orden de la escala.
 */
public final class EscalasSesion {

    private EscalasSesion() {
    }

    /** {@code sinValor} y los seis textos de {@link EscalaLlegada}. */
    public static List<String> textosLlegada(String sinValor) {
        List<String> t = new ArrayList<>();
        t.add(sinValor);
        for (EscalaLlegada e : EscalaLlegada.values()) t.add(e.texto());
        return t;
    }

    /** {@code sinValor} y los cinco textos de {@link EscalaFinal}. */
    public static List<String> textosFinal(String sinValor) {
        List<String> t = new ArrayList<>();
        t.add(sinValor);
        for (EscalaFinal e : EscalaFinal.values()) t.add(e.texto());
        return t;
    }

    /** El valor de la opción elegida (1 a 6); null si es «sin anotar». */
    public static Integer valorLlegada(int posicion) {
        EscalaLlegada[] v = EscalaLlegada.values();
        return posicion < 1 || posicion > v.length ? null : v[posicion - 1].valor();
    }

    /** La opción que le toca a un valor guardado; 0 (sin anotar) si es null o no existe. */
    public static int posicionLlegada(Integer valor) {
        EscalaLlegada[] v = EscalaLlegada.values();
        for (int i = 0; valor != null && i < v.length; i++) {
            if (v[i].valor() == valor) return i + 1;
        }
        return 0;
    }

    /** El valor de la opción elegida (1 a 5); null si es «sin anotar». */
    public static Integer valorFinal(int posicion) {
        EscalaFinal[] v = EscalaFinal.values();
        return posicion < 1 || posicion > v.length ? null : v[posicion - 1].valor();
    }

    /** La opción que le toca a un valor guardado; 0 (sin anotar) si es null o no existe. */
    public static int posicionFinal(Integer valor) {
        EscalaFinal[] v = EscalaFinal.values();
        for (int i = 0; valor != null && i < v.length; i++) {
            if (v[i].valor() == valor) return i + 1;
        }
        return 0;
    }

    /** El valor para una celda angosta de tabla: el número, o «—» si no hay. */
    public static String corto(Integer valor) {
        return valor == null ? "—" : String.valueOf(valor);
    }
}
