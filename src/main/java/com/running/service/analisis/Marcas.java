package com.running.service.analisis;

import com.running.registro.SalidaRegistro;
import java.util.ArrayList;
import java.util.List;

/** Mejores marcas a partir de las salidas hechas. */
public final class Marcas {

    /** Distancias estándar en km. */
    public static final List<Double> DISTANCIAS = List.of(5.0, 10.0, 21.1, 42.2);

    private static final double TOLERANCIA = 0.10;
    private static final double EPSILON = 1e-9;

    private Marcas() {}

    /**
     * Para cada distancia, la salida de menor ritmo cuya distancia real está dentro de ±10 %. Una distancia sin
     * ninguna salida no aparece. Las borradas no cuentan. Quien llama pasa solo carreras, tempos y salidas extra.
     */
    public static List<Marca> mejores(List<SalidaRegistro> salidas, List<Double> distancias) {
        List<Marca> marcas = new ArrayList<>();
        for (double km : distancias) {
            double minimo = km * 1000 * (1 - TOLERANCIA) - EPSILON;
            double maximo = km * 1000 * (1 + TOLERANCIA) + EPSILON;
            Marca mejor = null;
            for (SalidaRegistro s : salidas) {
                if (s.estaBorrada() || s.metros() <= 0 || s.metros() < minimo || s.metros() > maximo) continue;
                int ritmo = (int) Math.round(s.segundos() * 1000.0 / s.metros());
                if (mejor == null || ritmo < mejor.ritmoSegKm()) {
                    mejor = new Marca(km, ritmo, AnalisisPlan.fechaDe(s), s.id());
                }
            }
            if (mejor != null) marcas.add(mejor);
        }
        return List.copyOf(marcas);
    }
}
