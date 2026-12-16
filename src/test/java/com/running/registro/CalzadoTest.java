package com.running.registro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CalzadoTest {

    private static ZapatillaPlan zap(String id, double kmBase, UsoZapatilla... usos) {
        return new ZapatillaPlan(id, "Marca", id, List.of(usos), 500, kmBase, null);
    }

    private static SalidaRegistro salida(String id, String zap, int metros, String inicio, Boolean borrada) {
        return new SalidaRegistro(id, null, inicio, 1800, metros, null, null, null, null, null, "manual", null,
                borrada, null, zap);
    }

    @Test
    void kmHechosSumaBaseYSalidasPropias() {
        ZapatillaPlan z = zap("a", 100, UsoZapatilla.BASE);
        List<SalidaRegistro> s = List.of(
                salida("1", "a", 5000, "2026-12-01T08:00:00", null),
                salida("2", "a", 7000, "2026-12-02T08:00:00", null),
                salida("3", "b", 3000, "2026-12-03T08:00:00", null),
                salida("4", "a", 4000, "2026-12-04T08:00:00", true));
        assertEquals(112.0, Calzado.kmHechos(z, s, Set.of()), 1e-9);
    }

    @Test
    void kmEnElCelularNoCuentaDosVeces() {
        ZapatillaPlan z = zap("a", 100, UsoZapatilla.BASE);
        List<SalidaRegistro> s = List.of(salida("1", "a", 5000, "2026-12-01T08:00:00", null));
        assertEquals(100.0, Calzado.kmHechos(z, s, Set.of("1")), 1e-9);
    }

    @Test
    void idDesconocidoNoSuma() {
        ZapatillaPlan z = zap("a", 10, UsoZapatilla.BASE);
        List<SalidaRegistro> s = List.of(salida("1", "x", 5000, "2026-12-01T08:00:00", null));
        assertEquals(10.0, Calzado.kmHechos(z, s, Set.of()), 1e-9);
    }

    @Test
    void jubilaAlLlegarAlMaximo() {
        assertTrue(Calzado.jubilada(500, 500));
        assertFalse(Calzado.jubilada(499.9, 500));
    }

    @Test
    void porcentajeNoPasaDeCien() {
        assertEquals(78, Calzado.porcentaje(391, 500));
        assertEquals(100, Calzado.porcentaje(523, 500));
    }

    @Test
    void preseleccionPorUso() {
        ZapatillaPlan larga = zap("l", 0, UsoZapatilla.TIRADAS_LARGAS);
        ZapatillaPlan base = zap("b", 0, UsoZapatilla.BASE);
        List<SalidaRegistro> s = List.of(salida("1", "b", 5000, "2026-12-05T08:00:00", null));
        assertEquals(Optional.of("l"),
                Calzado.preseleccion("LARGA", List.of(base, larga), Map.of("l", 0.0, "b", 5.0), s));
    }

    @Test
    void preseleccionDesempataPorUltimaUsada() {
        ZapatillaPlan a = zap("a", 0, UsoZapatilla.BASE);
        ZapatillaPlan b = zap("b", 0, UsoZapatilla.BASE);
        List<SalidaRegistro> s = List.of(salida("1", "a", 5000, "2026-12-01T08:00:00", null),
                salida("2", "b", 5000, "2026-12-02T08:00:00", null));
        assertEquals(Optional.of("b"),
                Calzado.preseleccion("FUNDACION", List.of(a, b), Map.of("a", 5.0, "b", 5.0), s));
    }

    @Test
    void preseleccionNuncaJubilada() {
        ZapatillaPlan larga = zap("l", 0, UsoZapatilla.TIRADAS_LARGAS);
        ZapatillaPlan base = zap("b", 0, UsoZapatilla.BASE);
        List<SalidaRegistro> s = List.of(salida("1", "b", 5000, "2026-12-01T08:00:00", null));
        assertEquals(Optional.of("b"),
                Calzado.preseleccion("LARGA", List.of(larga, base), Map.of("l", 500.0, "b", 5.0), s));
    }

    @Test
    void salidaLibreUltimaUsada() {
        ZapatillaPlan a = zap("a", 0, UsoZapatilla.BASE);
        ZapatillaPlan b = zap("b", 0, UsoZapatilla.CARRERA);
        List<SalidaRegistro> s = List.of(salida("1", "a", 5000, "2026-12-01T08:00:00", null),
                salida("2", "b", 5000, "2026-12-02T08:00:00", null));
        assertEquals(Optional.of("b"), Calzado.preseleccion(null, List.of(a, b), Map.of("a", 5.0, "b", 5.0), s));
    }

    @Test
    void sinUsoPrimeraConEseUsoYSinActivasVacio() {
        ZapatillaPlan a = zap("a", 0, UsoZapatilla.BASE);
        ZapatillaPlan b = zap("b", 0, UsoZapatilla.UMBRAL);
        assertEquals(Optional.of("b"), Calzado.preseleccion("TEMPO", List.of(a, b), Map.of(), List.of()));
        assertEquals(Optional.of("a"), Calzado.preseleccion("LARGA", List.of(a, b), Map.of(), List.of()));
        assertEquals(Optional.empty(), Calzado.preseleccion("LARGA", List.of(a), Map.of("a", 500.0), List.of()));
    }

    @Test
    void cruceroEsUmbral() {
        assertEquals(Optional.of(UsoZapatilla.UMBRAL), UsoZapatilla.deTipo("CRUCERO"));
        assertEquals(Optional.empty(), UsoZapatilla.deTipo("OTRO"));
    }
}
