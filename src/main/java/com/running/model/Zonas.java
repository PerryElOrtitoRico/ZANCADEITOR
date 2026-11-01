package com.running.model;

import java.util.List;

/** Calcula las zonas de frecuencia cardíaca a partir de la FCU. */
public final class Zonas {

    private static final String[] NOMBRES = {"Aeróbica baja", "Aeróbica moderada", "Umbral", "VO₂máx", "Velocidad"};
    // Porcentajes de la FCU: {mínimo, máximo}; máximo 0 = sin tope.
    private static final int[][] PORCENTAJES = {{75, 80}, {81, 89}, {96, 100}, {102, 105}, {106, 0}};

    private Zonas() {}

    public static List<Zona> desdeFcu(int fcu) {
        Zona[] zonas = new Zona[PORCENTAJES.length];
        for (int i = 0; i < zonas.length; i++) {
            int[] p = PORCENTAJES[i];
            Integer max = p[1] == 0 ? null : porcentaje(fcu, p[1]);
            zonas[i] = new Zona(i + 1, NOMBRES[i], porcentaje(fcu, p[0]), max, null);
        }
        return List.of(zonas);
    }

    /** Las zonas de la FCU del corredor, con el ritmo de cada una si lo cargó. */
    public static List<Zona> desdeCorredor(Corredor corredor) {
        List<Zona> zonas = new java.util.ArrayList<>();
        for (Zona z : desdeFcu(corredor.fcu())) {
            zonas.add(new Zona(z.numero(), z.nombre(), z.fcMin(), z.fcMax(), corredor.ritmosSegKm().get(z.numero())));
        }
        return List.copyOf(zonas);
    }

    /** Porcentaje de la FCU redondeado a entero (mitades hacia arriba), sin errores de coma flotante. */
    private static int porcentaje(int fcu, int pct) {
        return (fcu * pct + 50) / 100;
    }
}
