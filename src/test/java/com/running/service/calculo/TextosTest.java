package com.running.service.calculo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.running.model.Bloque;
import com.running.model.Distancia;
import com.running.model.TipoSalida;
import java.time.DayOfWeek;
import java.util.List;
import org.junit.jupiter.api.Test;

class TextosTest {

    @Test
    void todosLosTiposTienenNombre() {
        for (TipoSalida t : TipoSalida.values()) {
            assertFalse(Textos.nombre(t).isBlank(), t.name());
        }
        assertEquals("Tirada larga con final rápido", Textos.nombre(TipoSalida.LARGA_FINAL_RAPIDO));
    }

    @Test
    void nombresDeDistanciaYDia() {
        assertEquals("10K", Textos.nombre(Distancia.K10));
        assertEquals("Media maratón", Textos.nombre(Distancia.MEDIA));
        assertEquals("Lunes", Textos.nombre(DayOfWeek.MONDAY));
        assertEquals("Domingo", Textos.nombre(DayOfWeek.SUNDAY));
    }

    @Test
    void ciclo() {
        assertEquals("Ciclo 3 · 10K · carrera 14/02/2027",
                Textos.ciclo(3, Distancia.K10, java.time.LocalDate.of(2027, 2, 14)));
    }

    @Test
    void bloqueSinPausaYRepetido() {
        com.running.model.RangoRitmo tempo = new com.running.model.RangoRitmo(362, 374);
        assertEquals("4 × 8' a 6:02–6:14", Textos.bloque(new Bloque(3, 8.0, null, 4, null, null), tempo, null));
        assertEquals("2,5 km a 6:02–6:14", Textos.bloque(new Bloque(3, null, 2.5, 1, null, null), tempo, null));
    }

    @Test
    void duracion() {
        assertEquals("45 min", Textos.duracion(45.4));
        assertEquals("1 h 05 min", Textos.duracion(65));
        assertEquals("2 h 00 min", Textos.duracion(120));
        assertEquals("0 min", Textos.duracion(0));
    }

    @Test
    void porcentaje() {
        assertEquals("81 %", Textos.porcentaje(0.806));
        assertEquals("0 %", Textos.porcentaje(0));
    }

    @Test
    void bloqueConRitmo() {
        com.running.model.RangoRitmo z1 = new com.running.model.RangoRitmo(438, 471);
        assertEquals("5' a 7:18–7:51", Textos.bloque(new com.running.model.Bloque(1, 5.0, null, 1, null, null), z1, null));
        assertEquals("1,6 km a 6:44–7:29", Textos.bloque(new com.running.model.Bloque(2, null, 1.6, 1, null, null),
                new com.running.model.RangoRitmo(404, 449), null));
        assertEquals("6 × (1' a 5:02–5:21 / 2' a 7:18–7:51)", Textos.bloque(new com.running.model.Bloque(5, 1.0, null, 6, 1, 2.0),
                new com.running.model.RangoRitmo(302, 321), z1));
        assertEquals("6 × (1'30\" a 5:02–5:21 / 2'30\" a 7:18–7:51)", Textos.bloque(
                new com.running.model.Bloque(5, 1.5, null, 6, 1, 2.5), new com.running.model.RangoRitmo(302, 321), z1));
    }

    @Test
    void estructuraDeUnaSalida() {
        com.running.model.Salida s = MenuSalidas.armar(TipoSalida.FUNDACION, 1, Tablas.originales(),
                com.running.service.ritmos.RitmosPrueba.ejemplo(), com.running.model.PerfilVelocidad.SPEEDSTER);
        assertEquals("5' a 7:18–7:51 · 10' a 6:43–7:11 · 5' a 7:18–7:51", Textos.estructura(s));
    }

    @Test
    void dia() {
        assertEquals("Día 2", Textos.dia(new DiaPlan(2, RolDia.RODAJE, null)));
        assertEquals("Carrera · mar 26/01", Textos.dia(new DiaPlan(0, RolDia.CARRERA, java.time.LocalDate.of(2027, 1, 26))));
    }
}
