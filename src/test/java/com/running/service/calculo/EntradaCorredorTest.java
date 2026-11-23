package com.running.service.calculo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class EntradaCorredorTest {

    @Test
    void ritmoSeLeeYSeFormatea() {
        assertEquals(330, EntradaCorredor.leerRitmo("5:30"));
        assertEquals(305, EntradaCorredor.leerRitmo(" 5:05 "));
        assertEquals("5:30", EntradaCorredor.formatearRitmo(330));
        assertEquals("4:05", EntradaCorredor.formatearRitmo(245));
    }

    @Test
    void ritmoInvalido() {
        for (String malo : new String[]{"", "abc", "5", "5:60", "5:3", "1:00", "20:00", "-4:00"}) {
            assertThrows(IllegalArgumentException.class, () -> EntradaCorredor.leerRitmo(malo), malo);
        }
    }

    @Test
    void kmAdmiteComa() {
        assertEquals(21.0975, EntradaCorredor.leerKm("21,0975"), 1e-9);
        assertEquals(5.0, EntradaCorredor.leerKm("5"), 1e-9);
        assertThrows(IllegalArgumentException.class, () -> EntradaCorredor.leerKm("0"));
        assertThrows(IllegalArgumentException.class, () -> EntradaCorredor.leerKm("x"));
        assertThrows(IllegalArgumentException.class, () -> EntradaCorredor.leerKm("500"));
    }

    @Test
    void kmSeFormateaSinCerosDeMas() {
        assertEquals("5", EntradaCorredor.formatearKm(5.0));
        assertEquals("21,0975", EntradaCorredor.formatearKm(21.0975));
        assertEquals("21,1", EntradaCorredor.formatearKm(21.1));
    }

    @Test
    void fcu() {
        assertNull(EntradaCorredor.errorFcu(0));
        assertNull(EntradaCorredor.errorFcu(170));
        assertNotNull(EntradaCorredor.errorFcu(60));
        assertNotNull(EntradaCorredor.errorFcu(300));
        assertEquals(170, EntradaCorredor.leerFcu(" 170 "));
        assertEquals(0, EntradaCorredor.leerFcu(""));
        assertThrows(IllegalArgumentException.class, () -> EntradaCorredor.leerFcu("ciento"));
        assertThrows(IllegalArgumentException.class, () -> EntradaCorredor.leerFcu("60"));
    }

    @Test
    void rangoSeLeeYSeFormatea() {
        assertEquals(new com.running.model.RangoRitmo(403, 431), EntradaCorredor.leerRango("6:43 - 7:11"));
        assertEquals(new com.running.model.RangoRitmo(403, 431), EntradaCorredor.leerRango("6:43–7:11"));
        assertEquals(new com.running.model.RangoRitmo(369, 369), EntradaCorredor.leerRango("6:09"));
        assertEquals("6:43–7:11", EntradaCorredor.formatearRango(new com.running.model.RangoRitmo(403, 431)));
        assertEquals("6:09", EntradaCorredor.formatearRango(new com.running.model.RangoRitmo(369, 369)));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> EntradaCorredor.leerRango("6:43 - 7:11 - 8:00"));
    }
}
