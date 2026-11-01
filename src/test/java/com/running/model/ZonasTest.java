package com.running.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;


import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ZonasTest {

    @Test
    void desdeFcu_170() {
        List<Zona> z = Zonas.desdeFcu(170);

        assertEquals(5, z.size());
        verificar(z.get(0), 1, "Aeróbica baja", 128, 136);
        verificar(z.get(1), 2, "Aeróbica moderada", 138, 151);
        verificar(z.get(2), 3, "Umbral", 163, 170);
        verificar(z.get(3), 4, "VO₂máx", 173, 179);
        verificar(z.get(4), 5, "Velocidad", 180, null);
    }

    @Test
    void desdeCorredor_poneLosRitmosCargados() {
        List<Zona> z = Zonas.desdeCorredor(new Corredor(170, Map.of(2, 330, 4, 270), Map.of()));

        assertEquals(Zonas.desdeFcu(170).get(0), z.get(0));
        assertEquals(330, z.get(1).ritmoSegKm());
        assertEquals(138, z.get(1).fcMin());
        assertNull(z.get(2).ritmoSegKm());
        assertEquals(270, z.get(3).ritmoSegKm());
    }

    private void verificar(Zona zona, int numero, String nombre, int fcMin, Integer fcMax) {
        assertEquals(numero, zona.numero());
        assertEquals(nombre, zona.nombre());
        assertEquals(fcMin, zona.fcMin());
        assertEquals(fcMax, zona.fcMax());
        assertNull(zona.ritmoSegKm());
    }
}
