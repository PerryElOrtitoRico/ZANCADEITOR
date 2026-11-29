package com.running.app.logica;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Qué archivos de la carpeta de RunnerUp todavía no se avisaron. Lógica pura. */
public final class NuevasDeRunnerUp {

    private NuevasDeRunnerUp() {}

    /** Un archivo de la carpeta: nombre y fecha de modificación en milisegundos. */
    public record Archivo(String nombre, long modificado) {}

    /** La clave con la que se marca un archivo como visto: {@code nombre|modificado}. */
    public static String clave(Archivo a) {
        return a.nombre() + "|" + a.modificado();
    }

    /**
     * Las claves de los archivos {@code .tcx} (sin importar mayúsculas) que no están en {@code vistos}, ordenadas por
     * {@code modificado} de menor a mayor (empate: por nombre).
     */
    public static List<String> nuevas(List<Archivo> enCarpeta, Set<String> vistos) {
        List<Archivo> candidatos = new ArrayList<>();
        for (Archivo a : enCarpeta) {
            if (a.nombre().toLowerCase(Locale.ROOT).endsWith(".tcx") && !vistos.contains(clave(a))) {
                candidatos.add(a);
            }
        }
        candidatos.sort(Comparator.comparingLong(Archivo::modificado).thenComparing(Archivo::nombre));
        List<String> res = new ArrayList<>();
        for (Archivo a : candidatos) {
            res.add(clave(a));
        }
        return res;
    }
}
