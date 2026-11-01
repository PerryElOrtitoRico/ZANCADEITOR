package com.running.app.logica;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.running.registro.BloquePlan;
import com.running.registro.PlanArchivo;
import com.running.registro.SalidaRegistro;
import com.running.registro.SesionPlan;
import com.running.registro.ZonaPlan;

import java.util.List;

import org.junit.jupiter.api.Test;

class TextosSesionTest {

    private static final List<ZonaPlan> ZONAS = List.of(
            new ZonaPlan(1, "Aeróbica baja", 128, 136, null),
            new ZonaPlan(2, "Aeróbica moderada", 138, 151, 360),
            new ZonaPlan(5, "Velocidad", 180, null, null));

    @Test
    void bloqueConFcYRitmo() {
        // Z5 no tiene tope de FC: "180+". La pausa va sin datos de zona.
        BloquePlan series = new BloquePlan(5, 1.0, null, 6, 1, 2.0);
        assertEquals("6 × 1' Z5 (180+ ppm) / 2' Z1", TextosSesion.bloque(series, ZONAS));
        // Z2 tiene rango de FC y ritmo.
        assertEquals("40' Z2 (138-151 ppm, 6:00 /km)", TextosSesion.bloque(new BloquePlan(2, 40.0, null, 1, null, null), ZONAS));
    }

    @Test
    void bloquePorKmYMinutosConDecimales() {
        assertEquals("5 km Z1 (128-136 ppm)", TextosSesion.bloque(new BloquePlan(1, null, 5.0, 1, null, null), ZONAS));
        assertEquals("2,5 km Z1 (128-136 ppm)", TextosSesion.bloque(new BloquePlan(1, null, 2.5, 1, null, null), ZONAS));
        assertEquals("4 × 3' Z2 (138-151 ppm, 6:00 /km) / 1,5'",
                TextosSesion.bloque(new BloquePlan(2, 3.0, null, 4, null, 1.5), ZONAS));
    }

    @Test
    void zonaQueNoEstaEnLaListaNoRompe() {
        assertEquals("10' Z4", TextosSesion.bloque(new BloquePlan(4, 10.0, null, 1, null, null), ZONAS));
    }

    @Test
    void tituloYLineaDelDia() {
        SesionPlan s = new SesionPlan("a", "2026-10-30", "SERIES_CORTAS", 1, "BASE", 50.0, List.of());
        assertEquals("Semana 1 · Series cortas", TextosSesion.titulo(s));
        assertEquals("vie 30/10 · Series cortas", TextosSesion.lineaDia(s));
        assertEquals("Base · 50 min", TextosSesion.faseYDuracion(s));
        SesionPlan carrera = new SesionPlan("b", "2027-04-18", "CARRERA", 24, "TAPER", 0.0, List.of());
        assertEquals("Taper", TextosSesion.faseYDuracion(carrera));
    }

    @Test
    void nombreDelPlan() {
        SesionPlan s = new SesionPlan("a", "2026-10-30", "LARGA", 1, "BASE", 60, List.of());
        assertEquals("Media 2026 · desde 30/10/2026",
                TextosSesion.nombrePlan(new PlanArchivo("running-plan", 1, 1, "Media 2026", List.of(), List.of(s))));
        assertEquals("Media 2026", TextosSesion.nombrePlan(new PlanArchivo("running-plan", 1, 1, "Media 2026", List.of(), List.of())));
    }

    @Test
    void filaDeSalidaAnotada() {
        SalidaRegistro s = new SalidaRegistro("x", "p", "2026-10-30T08:10:16.000Z", 1807, 3934, 139, null, null, null, null, "tcx", "x");
        assertEquals("30/10", TextosSesion.fechaCorta(s.inicio()));
        assertEquals("30:07", TextosSesion.tiempo(1807));
        assertEquals("1:05:00", TextosSesion.tiempo(3900));
        assertEquals("3,93 km", TextosSesion.km(3934));
        assertEquals("7:39 /km", TextosSesion.ritmo(1807, 3934));
        assertEquals("—", TextosSesion.ritmo(1807, 0));
    }

    @Test
    void minutosDeLaSesionRedondeadosAEntero() {
        SesionPlan s = new SesionPlan("a", "2026-10-30", "LARGA", 1, "BASE", 47.6, List.of());
        assertEquals("Base · 48 min", TextosSesion.faseYDuracion(s));
        assertEquals("Base · 47 min", TextosSesion.faseYDuracion(new SesionPlan("a", "2026-10-30", "LARGA", 1, "BASE", 47.4, List.of())));
    }

    @Test
    void bloqueConUnDecimalComoMucho() {
        assertEquals("1,3' Z1 (128-136 ppm)", TextosSesion.bloque(new BloquePlan(1, 1.2999, null, 1, null, null), ZONAS));
    }

    @Test
    void nombresDeTipoConTildesComoEnLaPc() {
        assertEquals("Fundación", TextosSesion.tipo("FUNDACION"));
        assertEquals("Recuperación", TextosSesion.tipo("RECUPERACION"));
        assertEquals("Final rápido", TextosSesion.tipo("FINAL_RAPIDO"));
        assertEquals("Larga con final rápido", TextosSesion.tipo("LARGA_FINAL_RAPIDO"));
        SesionPlan s = new SesionPlan("a", "2026-10-30", "FUNDACION", 1, "BASE", 40, List.of());
        assertEquals("vie 30/10 · Fundación", TextosSesion.lineaDia(s));
    }
}
