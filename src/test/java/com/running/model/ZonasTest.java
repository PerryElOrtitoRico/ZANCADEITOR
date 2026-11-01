package com.running.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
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

    private void verificar(Zona zona, int numero, String nombre, int fcMin, Integer fcMax) {
        assertEquals(numero, zona.numero());
        assertEquals(nombre, zona.nombre());
        assertEquals(fcMin, zona.fcMin());
        assertEquals(fcMax, zona.fcMax());
        assertNull(zona.ritmoSegKm());
    }
}
