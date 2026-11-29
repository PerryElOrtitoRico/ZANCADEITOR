package com.running.registro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class VueltasContraPlanTest {

    private static VueltaTcx vuelta(int segundos, int metros) {
        return new VueltaTcx(null, segundos, metros, "Active", null, null, null, null, null);
    }

    private static DetalleTcx detalle(VueltaTcx... vueltas) {
        return new DetalleTcx(null, null, null, null, null, null, null, null, null, List.of(vueltas));
    }

    /** Un bloque de trabajo en la zona dada con ese rango de ritmo, sin pausa. */
    private static BloquePlan bloque(int zona, int min, int max) {
        return new BloquePlan(zona, 30.0, null, 1, null, null, min, max, null, null);
    }

    private static SesionPlan sesion(BloquePlan... bloques) {
        return new SesionPlan("s1", 1, 1, "RODAJE", null, "RODAJE", 1, 30, 5, List.of(bloques));
    }

    private static final List<ZonaPlan> CON_RITMOS = List.of(new ZonaPlan(1, "Z1", 100, 120, 420),
            new ZonaPlan(2, "Z2", 121, 140, 360), new ZonaPlan(3, "Z3", 141, 160, 300));
    private static final List<ZonaPlan> SIN_RITMOS = List.of(new ZonaPlan(1, "Z1", 100, 120, null),
            new ZonaPlan(2, "Z2", 121, 140, null));

    @Test
    void zonaDe_laMasCercana() {
        assertEquals(2, VueltasContraPlan.zonaDe(372, null, CON_RITMOS));
        assertEquals(3, VueltasContraPlan.zonaDe(250, null, CON_RITMOS));
        assertEquals(1, VueltasContraPlan.zonaDe(500, null, CON_RITMOS));
    }

    @Test
    void zonaDe_empateGanaLaDeNumeroMenor() {
        assertEquals(2, VueltasContraPlan.zonaDe(330, null, CON_RITMOS));
        assertEquals(1, VueltasContraPlan.zonaDe(390, null, CON_RITMOS));
    }

    @Test
    void zonaDe_ignoraZonasSinRitmo() {
        var zonas = List.of(new ZonaPlan(1, "Z1", 100, 120, null), new ZonaPlan(2, "Z2", 121, 140, 360));
        assertEquals(2, VueltasContraPlan.zonaDe(500, null, zonas));
    }

    @Test
    void zonaDe_sinRitmosPorZona_usaElRangoDelPrimerBloque() {
        var s = sesion(bloque(2, 340, 380), bloque(3, 300, 345));
        assertEquals(2, VueltasContraPlan.zonaDe(350, s, SIN_RITMOS));
        assertEquals(3, VueltasContraPlan.zonaDe(310, s, SIN_RITMOS));
        assertEquals(3, VueltasContraPlan.zonaDe(300, s, null));
    }

    @Test
    void zonaDe_fueraDeRango_o_sinSesion_esNull() {
        var s = sesion(bloque(2, 340, 380));
        assertNull(VueltasContraPlan.zonaDe(500, s, SIN_RITMOS));
        assertNull(VueltasContraPlan.zonaDe(350, null, SIN_RITMOS));
    }

    @Test
    void pedida_zonaDeTrabajoOPausa() {
        var s = sesion(new BloquePlan(4, null, 1.0, 4, 1, 2.0, 280, 300, 400, 450), bloque(2, 340, 380));
        assertTrue(VueltasContraPlan.pedida(4, s));
        assertTrue(VueltasContraPlan.pedida(1, s));
        assertTrue(VueltasContraPlan.pedida(2, s));
        assertFalse(VueltasContraPlan.pedida(3, s));
    }

    @Test
    void lineas_pedidoYNoPedido() {
        var s = sesion(bloque(2, 340, 380));
        var d = detalle(vuelta(372, 1000), vuelta(300, 1000));
        assertEquals(List.of("1. 1,00 km · 6:12/km · Z2 · pedido", "2. 1,00 km · 5:00/km · Z3 · no pedido"),
                VueltasContraPlan.lineas(d, s, CON_RITMOS));
    }

    @Test
    void lineas_extraNoAgregaPedido() {
        var d = detalle(vuelta(372, 1000));
        assertEquals(List.of("1. 1,00 km · 6:12/km · Z2"), VueltasContraPlan.lineas(d, null, CON_RITMOS));
    }

    @Test
    void lineas_fueraDeLosRitmos() {
        var s = sesion(bloque(2, 340, 380));
        var d = detalle(vuelta(500, 1000));
        assertEquals(List.of("1. 1,00 km · 8:20/km · fuera de los ritmos"),
                VueltasContraPlan.lineas(d, s, SIN_RITMOS));
    }

    @Test
    void lineas_vueltaDeCeroMetrosSeSaltea_yLaNumeracionSigueElLugarOriginal() {
        var s = sesion(bloque(2, 340, 380));
        var d = detalle(vuelta(60, 0), vuelta(372, 1000), vuelta(30, 500));
        var l = VueltasContraPlan.lineas(d, s, CON_RITMOS);
        assertEquals(2, l.size());
        assertEquals("2. 1,00 km · 6:12/km · Z2 · pedido", l.get(0));
        assertEquals("3. 0,50 km · 1:00/km · Z3 · no pedido", l.get(1));
    }

    @Test
    void lineas_sinVueltas_vacia() {
        assertEquals(List.of(), VueltasContraPlan.lineas(detalle(), sesion(), CON_RITMOS));
        assertEquals(List.of(), VueltasContraPlan.lineas(null, sesion(), CON_RITMOS));
    }

    @Test
    void zonasConRitmo_salenDeLosBloquesDelPlanYUnaVueltaPuedeSerNoPedida() {
        SesionPlan rodaje = sesion(bloque(2, 350, 370));
        SesionPlan series = new SesionPlan("s2", 1, 2, "CALIDAD", null, "SERIES", 1, 40, 7,
                List.of(new BloquePlan(4, null, 1.0, 5, 1, 2.0, 280, 290, 400, 440)));
        PlanArchivo plan = new PlanArchivo("running-plan", 2, 7L, "x", List.of(), SIN_RITMOS, List.of(rodaje, series));

        List<ZonaPlan> zonas = VueltasContraPlan.zonasConRitmo(plan);

        assertEquals(List.of(new ZonaPlan(1, "Z1", 0, null, 420), new ZonaPlan(2, "Z2", 0, null, 360),
                new ZonaPlan(4, "Z4", 0, null, 285)), zonas);
        // Una vuelta a 4:50 en el rodaje cae en Z4, que el rodaje no pedía
        assertEquals(List.of("1. 1,00 km · 4:50/km · Z4 · no pedido"),
                VueltasContraPlan.lineas(detalle(vuelta(290, 1000)), rodaje, zonas));
        // Si las zonas ya traen ritmo, se usan esas
        PlanArchivo conRitmos = new PlanArchivo("running-plan", 2, 7L, "x", List.of(), CON_RITMOS, List.of(rodaje));
        assertEquals(CON_RITMOS, VueltasContraPlan.zonasConRitmo(conRitmos));
    }
}
