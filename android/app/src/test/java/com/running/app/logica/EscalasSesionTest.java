package com.running.app.logica;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;

import org.junit.jupiter.api.Test;

class EscalasSesionTest {

    @Test
    void llegada_sinAnotarMasLosSeisTextos() {
        List<String> t = EscalasSesion.textosLlegada("Sin anotar");
        assertEquals(7, t.size());
        assertEquals("Sin anotar", t.get(0));
        assertEquals("Bien descansado y con ganas de entrenar", t.get(1));
        assertEquals("Mal descansado y sin ganas de entrenar", t.get(6));
    }

    @Test
    void final_sinAnotarMasLosCincoTextos() {
        List<String> t = EscalasSesion.textosFinal("Sin anotar");
        assertEquals(List.of("Sin anotar", "Destruido", "Cansado", "Normal", "Bien", "Con energía"), t);
    }

    @Test
    void posicionesYValores() {
        assertNull(EscalasSesion.valorLlegada(0));
        assertEquals(6, EscalasSesion.valorLlegada(1));
        assertEquals(1, EscalasSesion.valorLlegada(6));
        assertEquals(1, EscalasSesion.posicionLlegada(6));
        assertEquals(0, EscalasSesion.posicionLlegada(null));
        assertNull(EscalasSesion.valorFinal(0));
        assertEquals(1, EscalasSesion.valorFinal(1));
        assertEquals(5, EscalasSesion.valorFinal(5));
        assertEquals(3, EscalasSesion.posicionFinal(3));
        assertEquals(0, EscalasSesion.posicionFinal(null));
        // fuera de rango: sin anotar
        assertNull(EscalasSesion.valorFinal(9));
        assertEquals(0, EscalasSesion.posicionFinal(9));
    }

    @Test
    void cortoParaLaTabla() {
        assertEquals("—", EscalasSesion.corto(null));
        assertEquals("4", EscalasSesion.corto(4));
    }
}
