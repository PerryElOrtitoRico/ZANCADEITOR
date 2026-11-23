package com.running.service.calculo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.model.BloquePrograma;
import com.running.model.Corredor;
import com.running.model.Fase;
import com.running.model.PerfilVelocidad;
import com.running.service.ritmos.RitmosPrueba;
import java.util.List;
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

    private static final List<BloquePrograma> BLOQUES = List.of(new BloquePrograma(Fase.BASE, 3));

    @Test
    void parametrosConRitmos() {
        Corredor c = new Corredor(0, RitmosPrueba.ejemplo(), PerfilVelocidad.SPEEDSTER, Map.of());
        LocalDate inicio = LocalDate.of(2026, 11, 30);
        Parametros p = EntradaPlan.parametros(Distancia.K10, HOY.plusWeeks(12), 2, 5, inicio, BLOQUES, c);
        assertEquals(new Parametros(Distancia.K10, HOY.plusWeeks(12), 2, 5, inicio, BLOQUES), p);
    }

    @Test
    void sinRitmosNoGenera() {
        Corredor sin = new Corredor(172, null, PerfilVelocidad.SPEEDSTER, Map.of());
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> EntradaPlan.parametros(Distancia.K10, HOY.plusWeeks(12), 2, 5, HOY, BLOQUES, sin));
        assertEquals("Cargá el PDF de McMillan o tus ritmos en la pestaña Corredor.", e.getMessage());
    }

    @Test
    void proximoLunes() {
        assertEquals(LocalDate.of(2026, 11, 30), EntradaPlan.proximoLunes(LocalDate.of(2026, 11, 23).plusDays(1)));
        assertEquals(LocalDate.of(2026, 11, 23), EntradaPlan.proximoLunes(LocalDate.of(2026, 11, 23)));
    }

    @Test
    void ritmosIncompletosNoGeneran() {
        var e0 = RitmosPrueba.ejemplo();
        var sinEasy = new java.util.HashMap<>(e0.entrenamiento());
        sinEasy.remove(com.running.model.RitmosMcMillan.EASY);
        Corredor c = new Corredor(0, new com.running.model.RitmosMcMillan(sinEasy, e0.speed(), e0.sprint(), null, null,
                null), PerfilVelocidad.SPEEDSTER, Map.of());
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> EntradaPlan.parametros(Distancia.K10, HOY.plusWeeks(12), 2, 5, HOY, BLOQUES, c));
        assertTrue(e.getMessage().contains("Easy"), e.getMessage());
    }
}
