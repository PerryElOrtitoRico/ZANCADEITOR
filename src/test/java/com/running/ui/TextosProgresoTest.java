package com.running.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class TextosProgresoTest {

    @Test
    void avisoPanelSoloConEnviosEsperando() {
        assertNull(TextosProgreso.avisoPanel(false, 3), "sin Panel configurado no hay píldora");
        assertNull(TextosProgreso.avisoPanel(true, 0));
        assertEquals("1 envío esperando al Panel", TextosProgreso.avisoPanel(true, 1));
        assertEquals("4 envíos esperando al Panel", TextosProgreso.avisoPanel(true, 4));
    }
}
