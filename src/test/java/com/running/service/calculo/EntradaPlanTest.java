package com.running.service.calculo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.model.Corredor;
import com.running.model.Distancia;
import com.running.model.Parametros;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EntradaPlanTest {

    private static final LocalDate HOY = LocalDate.of(2026, 11, 2);

    @Test
    void leerFecha() {
        assertEquals(LocalDate.of(2027, 2, 14), EntradaPlan.leerFecha(" 14/02/2027 "));
        assertEquals("14/02/2027", EntradaPlan.formatearFecha(LocalDate.of(2027, 2, 14)));
        assertThrows(IllegalArgumentException.class, () -> EntradaPlan.leerFecha(""));
        assertThrows(IllegalArgumentException.class, () -> EntradaPlan.leerFecha("2027-02-14"));
        assertThrows(IllegalArgumentException.class, () -> EntradaPlan.leerFecha("31/02/2027"));
    }

    @Test
    void parametros_tomaLaFcuDelCorredor() {
        Corredor c = new Corredor(172, Map.of(2, 330), Map.of());
        Parametros p = EntradaPlan.parametros(Distancia.K10, HOY.plusWeeks(12), 2, 5, c, HOY);
        assertEquals(new Parametros(Distancia.K10, HOY.plusWeeks(12), 2, 5, 172, HOY), p);
    }

    @Test
    void parametros_sinFcuManda_alaPestanaCorredor() {
        Corredor sin = new Corredor(0, Map.of(), Map.of());
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> EntradaPlan.parametros(Distancia.K10, HOY.plusWeeks(12), 2, 5, sin, HOY));
        assertTrue(e.getMessage().contains("pestaña Corredor"));
    }

    @Test
    void ritmoZ2() {
        assertEquals(330, EntradaPlan.ritmoZ2(new Corredor(170, Map.of(2, 330, 3, 300), Map.of())));
        assertNull(EntradaPlan.ritmoZ2(new Corredor(170, Map.of(3, 300), Map.of())));
    }
}
