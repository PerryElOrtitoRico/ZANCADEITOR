package com.running.registro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class EscalasTest {

    @Test
    void llegada_seisValoresDe6A1() {
        EscalaLlegada[] v = EscalaLlegada.values();
        assertEquals(6, v.length);
        for (int i = 0; i < v.length; i++) assertEquals(6 - i, v[i].valor());
        assertEquals("Bien descansado y con ganas de entrenar", EscalaLlegada.deValor(6).texto());
        assertEquals("Bien descansado", EscalaLlegada.deValor(5).texto());
        assertEquals("Bien descansado pero distraído", EscalaLlegada.deValor(4).texto());
        assertEquals("Mal descansado pero con ganas de entrenar", EscalaLlegada.deValor(3).texto());
        assertEquals("Mal descansado", EscalaLlegada.deValor(2).texto());
        assertEquals("Mal descansado y sin ganas de entrenar", EscalaLlegada.deValor(1).texto());
        assertThrows(IllegalArgumentException.class, () -> EscalaLlegada.deValor(7));
        assertThrows(IllegalArgumentException.class, () -> EscalaLlegada.deValor(0));
    }

    @Test
    void final_cincoValoresDe1A5() {
        EscalaFinal[] v = EscalaFinal.values();
        assertEquals(5, v.length);
        for (int i = 0; i < v.length; i++) assertEquals(i + 1, v[i].valor());
        assertEquals("Destruido", EscalaFinal.deValor(1).texto());
        assertEquals("Cansado", EscalaFinal.deValor(2).texto());
        assertEquals("Normal", EscalaFinal.deValor(3).texto());
        assertEquals("Bien", EscalaFinal.deValor(4).texto());
        assertEquals("Con energía", EscalaFinal.deValor(5).texto());
        assertThrows(IllegalArgumentException.class, () -> EscalaFinal.deValor(6));
    }
}
