package com.running.service.analisis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.registro.SalidaRegistro;
import java.util.List;
import org.junit.jupiter.api.Test;

class MarcasTest {

    private static final List<Double> DISTANCIAS = List.of(5.0, 10.0, 21.1, 42.2);

    private static SalidaRegistro salida(String id, String fecha, int segundos, int metros) {
        return new SalidaRegistro(id, null, fecha + "T08:00:00", segundos, metros, null, null, null, null, null,
                "manual", null);
    }

    @Test
    void marcas_dentroDel10() {
        // 3,93 km queda fuera de 5 km (mínimo 4,5); 4,6 km entra
        assertTrue(Marcas.mejores(List.of(salida("a", "2026-11-01", 1200, 3930)), DISTANCIAS).isEmpty());
        List<Marca> m = Marcas.mejores(List.of(salida("a", "2026-11-01", 1380, 4600)), DISTANCIAS);
        assertEquals(1, m.size());
        assertEquals(5.0, m.get(0).km());
        assertEquals(300, m.get(0).ritmoSegKm());
        assertEquals("2026-11-01", m.get(0).fecha());
        assertEquals("a", m.get(0).idSalida());
    }

    @Test
    void elegirLaMasRapida() {
        List<Marca> m = Marcas.mejores(List.of(
                salida("lenta", "2026-10-01", 1650, 5000),
                salida("rapida", "2026-10-15", 1500, 5000)), DISTANCIAS);
        assertEquals("rapida", m.get(0).idSalida());
        assertEquals(300, m.get(0).ritmoSegKm());
    }

    @Test
    void unaSalidaPuedeServirParaVariasDistancias() {
        // 10,4 km: está dentro de ±10 % de 10 km, no de 5 km
        List<Marca> m = Marcas.mejores(List.of(salida("a", "2026-11-01", 3120, 10400)), DISTANCIAS);
        assertEquals(1, m.size());
        assertEquals(10.0, m.get(0).km());
    }

    @Test
    void lasBorradasNoCuentan() {
        SalidaRegistro borrada = new SalidaRegistro("b", null, "2026-11-01T08:00:00", 1200, 5000, null, null, null, null,
                null, "manual", null, true);
        assertTrue(Marcas.mejores(List.of(borrada), DISTANCIAS).isEmpty());
    }
}
