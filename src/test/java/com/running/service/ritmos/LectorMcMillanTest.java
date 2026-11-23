package com.running.service.ritmos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.model.PerfilVelocidad;
import com.running.model.RangoRitmo;
import com.running.model.RitmosMcMillan;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class LectorMcMillanTest {

    private static final LocalDate HOY = LocalDate.of(2026, 11, 23);

    @Test
    void leeElPdfDeEjemplo() {
        RitmosMcMillan r = LectorMcMillan.leer(RitmosPrueba.pdfEjemplo(), HOY);
        assertEquals(new RangoRitmo(438, 471), r.entrenamiento().get(RitmosMcMillan.RECOVERY));
        assertEquals(new RangoRitmo(403, 431), r.entrenamiento().get(RitmosMcMillan.EASY));
        assertEquals(new RangoRitmo(404, 449), r.entrenamiento().get(RitmosMcMillan.LONG));
        assertEquals(new RangoRitmo(362, 374), r.entrenamiento().get(RitmosMcMillan.TEMPO));
        assertEquals(new RangoRitmo(352, 362), r.entrenamiento().get(RitmosMcMillan.CRUISE));
        assertEquals(new RangoRitmo(369, 369), r.entrenamiento().get(RitmosMcMillan.THRESHOLD));
        assertEquals(new RangoRitmo(317, 317), r.entrenamiento().get(RitmosMcMillan.VO2MAX));
        assertEquals(new RangoRitmo(264, 264), r.entrenamiento().get(RitmosMcMillan.GOAL));
        assertEquals(new RangoRitmo(388, 392), r.entrenamiento().get(RitmosMcMillan.BAKKEN));
        assertEquals(new RangoRitmo(302, 321), r.speed().get(PerfilVelocidad.SPEEDSTER).get(400));
        assertEquals(new RangoRitmo(323, 338), r.speed().get(PerfilVelocidad.SPEEDSTER).get(1000));
        assertEquals(new RangoRitmo(326, 337), r.speed().get(PerfilVelocidad.SPEEDSTER).get(1200));
        assertEquals(new RangoRitmo(309, 328), r.speed().get(PerfilVelocidad.ENDURANCE_MONSTER).get(400));
        assertEquals(new RangoRitmo(268, 308), r.sprint().get(PerfilVelocidad.ENDURANCE_MONSTER).get(300));
        assertEquals(6, r.speed().get(PerfilVelocidad.ENDURANCE_MONSTER).size());
        assertEquals(5, r.sprint().get(PerfilVelocidad.SPEEDSTER).size());
        assertEquals("5 km · 29:41", r.origen());
        assertEquals("5 km · 22:00", r.objetivo());
        assertEquals(HOY, r.cargado());
    }

    @Test
    void textoSinCruiseFalla() {
        String texto = LectorMcMillan.texto(RitmosPrueba.pdfEjemplo()).replaceAll("(?m)^.*Cruise Intervals.*$", "");
        McMillanInvalidoException e = assertThrows(McMillanInvalidoException.class,
                () -> LectorMcMillan.leerTexto(texto, HOY));
        assertTrue(e.getMessage().contains("Cruise Intervals"), e.getMessage());
    }

    @Test
    void pdfQueNoEsDeMcMillanFalla() {
        McMillanInvalidoException e = assertThrows(McMillanInvalidoException.class,
                () -> LectorMcMillan.leerTexto("Hola", HOY));
        assertTrue(e.getMessage().contains("no parece un PDF de la calculadora de McMillan"), e.getMessage());
    }

    @Test
    void pdfEnMillasFalla() {
        String texto = LectorMcMillan.texto(RitmosPrueba.pdfEjemplo()).replace("/km", "/mi").replace("km)", "mi)");
        McMillanInvalidoException e = assertThrows(McMillanInvalidoException.class,
                () -> LectorMcMillan.leerTexto(texto, HOY));
        assertTrue(e.getMessage().contains("km"), e.getMessage());
    }
}
