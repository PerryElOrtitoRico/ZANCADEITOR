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
    void estructura_bloques() {
        assertEquals("45 min Z2", Textos.estructura(List.of(new Bloque(2, 45.0, null, 1, null, null))));
        assertEquals("5 km Z2", Textos.estructura(List.of(new Bloque(2, null, 5.0, 1, null, null))));
        assertEquals("2,5 km Z2", Textos.estructura(List.of(new Bloque(2, null, 2.5, 1, null, null))));
        assertEquals("10 min Z2; 6 × (3 min Z4 + 2 min Z1); 10 min Z1", Textos.estructura(List.of(
                new Bloque(2, 10.0, null, 1, null, null),
                new Bloque(4, 3.0, null, 6, 1, 2.0),
                new Bloque(1, 10.0, null, 1, null, null))));
        assertEquals("4 × 8 min Z3", Textos.estructura(List.of(new Bloque(3, 8.0, null, 4, null, null))));
        assertEquals("", Textos.estructura(List.of()));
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
}
