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
        verificar(z.get(0), 1, 128, 136);
        verificar(z.get(1), 2, 138, 151);
        verificar(z.get(2), 3, 163, 170);
        verificar(z.get(3), 4, 173, 179);
        verificar(z.get(4), 5, 180, null);
    }

    private void verificar(Zona zona, int numero, int fcMin, Integer fcMax) {
        assertEquals(numero, zona.numero());
        assertEquals(fcMin, zona.fcMin());
        assertEquals(fcMax, zona.fcMax());
        assertNull(zona.ritmoSegKm());
    }
}
