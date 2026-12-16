package com.running.app.logica;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.registro.PlanArchivo;
import com.running.registro.RegistroArchivo;
import com.running.registro.SalidaRegistro;
import com.running.registro.UsoZapatilla;
import com.running.registro.ZapatillaPlan;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

class OpcionesZapatillaTest {

    private static ZapatillaPlan zap(String id, double kmMaximos, double kmBase, UsoZapatilla... usos) {
        return new ZapatillaPlan(id, "Marca" + id, "Modelo" + id, List.of(usos), kmMaximos, kmBase, null);
    }

    private static PlanArchivo plan(List<String> contadas, ZapatillaPlan... calzado) {
        return new PlanArchivo("running-plan", 2, 1, "P", List.of(), List.of(), List.of(), List.of(calzado), contadas);
    }

    private static RegistroArchivo registro(SalidaRegistro... salidas) {
        return new RegistroArchivo("running-registro", 1, List.of(salidas));
    }

    private static SalidaRegistro salida(String id, String zap, int metros, String inicio) {
        return new SalidaRegistro(id, null, inicio, 1800, metros, null, null, null, null, null, "manual", null,
                null, null, zap);
    }

    @Test
    void opcionesOrdenYSinZapatilla() {
        // a: 100/500 = 20 %; b: 300/500 + 20 km del celular = 64 %; c: 600/500, jubilada; d: 100/1000 = 10 %
        PlanArchivo p = plan(List.of(), zap("a", 500, 100), zap("b", 500, 300), zap("c", 500, 600), zap("d", 1000, 100));
        List<OpcionesZapatilla.OpcionZapatilla> o = OpcionesZapatilla.opciones(p,
                registro(salida("s1", "b", 20000, "2026-12-01T08:00:00")));
        assertEquals(Arrays.asList("b", "a", "d", "c", null), o.stream().map(OpcionesZapatilla.OpcionZapatilla::id).toList());
        assertEquals("Marcab Modelob", o.get(0).texto());
        assertTrue(o.get(3).texto().startsWith("Marcac Modeloc") && o.get(3).texto().endsWith("(jubilada)"));
        assertEquals("Sin zapatilla", o.get(4).texto());
    }

    @Test
    void lasSalidasYaContadasNoSumanDosVeces() {
        // Sin «s1» contada, b quedaría jubilada (480 + 30 km); contada, sigue activa y antes que a.
        PlanArchivo p = plan(List.of("s1"), zap("a", 500, 10), zap("b", 500, 480));
        List<OpcionesZapatilla.OpcionZapatilla> o = OpcionesZapatilla.opciones(p,
                registro(salida("s1", "b", 30000, "2026-12-01T08:00:00")));
        assertEquals(Arrays.asList("b", "a", null), o.stream().map(OpcionesZapatilla.OpcionZapatilla::id).toList());
    }

    @Test
    void sinCalzadoNoHayOpciones() {
        assertTrue(OpcionesZapatilla.opciones(plan(List.of()), registro()).isEmpty());
        assertNull(OpcionesZapatilla.inicial(plan(List.of()), registro(), "LARGA"));
    }

    @Test
    void inicialSegunTipoDeSesion() {
        PlanArchivo p = plan(List.of(), zap("base", 500, 10, UsoZapatilla.BASE),
                zap("larga", 500, 10, UsoZapatilla.TIRADAS_LARGAS), zap("vieja", 500, 600, UsoZapatilla.CARRERA));
        RegistroArchivo r = registro(salida("s1", "base", 5000, "2026-12-01T08:00:00"),
                salida("s2", "larga", 5000, "2026-11-01T08:00:00"));
        assertEquals("larga", OpcionesZapatilla.inicial(p, r, "LARGA"));
        assertEquals("base", OpcionesZapatilla.inicial(p, r, "FUNDACION"));
        assertEquals("base", OpcionesZapatilla.inicial(p, r, null)); // salida libre: la última usada
        assertEquals("base", OpcionesZapatilla.inicial(p, r, "CARRERA")); // la de carrera está jubilada
    }

    @Test
    void indiceDeUnIdDesconocidoEsSinZapatilla() {
        PlanArchivo p = plan(List.of(), zap("a", 500, 10));
        List<OpcionesZapatilla.OpcionZapatilla> o = OpcionesZapatilla.opciones(p, registro());
        assertEquals(0, OpcionesZapatilla.indice(o, "a"));
        assertEquals(1, OpcionesZapatilla.indice(o, "borrada"));
        assertEquals(1, OpcionesZapatilla.indice(o, null));
    }

    @Test
    void tarjetasReflejanUnaSalidaNueva() {
        PlanArchivo p = plan(List.of(), zap("a", 500, 391));
        List<OpcionesZapatilla.TarjetaDatos> t = OpcionesZapatilla.tarjetas(p,
                registro(salida("s1", "a", 9000, "2026-12-01T08:00:00")));
        assertEquals(1, t.size());
        assertEquals("400/500 km", t.get(0).km());
        assertEquals(80, t.get(0).porcentaje());
        assertEquals("Marcaa Modeloa", t.get(0).titulo());
    }

    @Test
    void tarjetaJubiladaSinPorcentajeYAlFinal() {
        PlanArchivo p = plan(List.of(), zap("a", 500, 510), zap("b", 500, 100));
        List<OpcionesZapatilla.TarjetaDatos> t = OpcionesZapatilla.tarjetas(p, registro());
        assertEquals("Marcab Modelob", t.get(0).titulo());
        assertNull(t.get(1).porcentaje());
        assertEquals("510/500 km", t.get(1).km());
    }

    @Test
    void fotoConBase64DaniadoQuedaSinFoto() {
        PlanArchivo p = plan(List.of(), new ZapatillaPlan("a", "M", "X", List.of(), 500, 10, "%%%no-base64"));
        assertNull(OpcionesZapatilla.tarjetas(p, registro()).get(0).foto());
    }
}
