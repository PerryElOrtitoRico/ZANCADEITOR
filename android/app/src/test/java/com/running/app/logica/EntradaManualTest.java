package com.running.app.logica;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class EntradaManualTest {

    @Test
    void tiempo() {
        assertEquals(1807, EntradaManual.segundos("30:07"));
        assertEquals(3900, EntradaManual.segundos("1:05:00"));
        assertEquals(2700, EntradaManual.segundos(" 45 "), "un solo número son minutos");
        for (String malo : new String[]{"", "abc", "0", "12:75", "-5", "1:2:3:4"}) {
            assertThrows(IllegalArgumentException.class, () -> EntradaManual.segundos(malo), malo);
        }
    }

    @Test
    void distancia() {
        assertEquals(3934, EntradaManual.metros("3,934"));
        assertEquals(5000, EntradaManual.metros("5"));
        assertEquals(10500, EntradaManual.metros("10.5"));
        for (String malo : new String[]{"", "x", "0", "-1", "500"}) {
            assertThrows(IllegalArgumentException.class, () -> EntradaManual.metros(malo), malo);
        }
    }

    @Test
    void fecha() {
        assertEquals("2026-11-01T00:00:00", EntradaManual.inicio("2026-11-01"));
        assertThrows(IllegalArgumentException.class, () -> EntradaManual.inicio("1/11/2026"));
        assertThrows(IllegalArgumentException.class, () -> EntradaManual.inicio("2026-13-40"));
    }

    @Test
    void fc_vacioEsSinDatoYFueraDeRangoFalla() {
        assertEquals(null, EntradaManual.fc(""));
        assertEquals(null, EntradaManual.fc("  "));
        assertEquals(167, EntradaManual.fc(" 167 "));
        assertThrows(IllegalArgumentException.class, () -> EntradaManual.fc("abc"));
        assertThrows(IllegalArgumentException.class, () -> EntradaManual.fc("167,5"));
        assertThrows(IllegalArgumentException.class, () -> EntradaManual.fc("20"));
        assertThrows(IllegalArgumentException.class, () -> EntradaManual.fc("300"));
    }
}
