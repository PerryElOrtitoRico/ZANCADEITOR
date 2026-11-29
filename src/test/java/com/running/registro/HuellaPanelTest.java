package com.running.registro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HuellaPanelTest {

    private static RegistroPanel registro(String resumen, long ahora, boolean borrado) {
        return new RegistroPanel("esfuerzo", "running", "run:a1", "running", "2026-11-03", 30, resumen, "{}", 4, null,
                null, "celu", ahora, borrado);
    }

    @Test
    void esSha256EnHexadecimalMinuscula() {
        String h = HuellaPanel.huella(registro("Tempo", 1L, false));
        assertEquals(64, h.length());
        assertTrue(h.matches("[0-9a-f]{64}"));
    }

    @Test
    void laHoraNoCuenta() {
        assertEquals(HuellaPanel.huella(registro("Tempo", 1L, false)), HuellaPanel.huella(registro("Tempo", 999L, false)));
    }

    @Test
    void cualquierOtroCampoCuenta() {
        String base = HuellaPanel.huella(registro("Tempo", 1L, false));
        assertNotEquals(base, HuellaPanel.huella(registro("Tempo · FC 150", 1L, false)));
        assertNotEquals(base, HuellaPanel.huella(registro("Tempo", 1L, true)));
    }
}
