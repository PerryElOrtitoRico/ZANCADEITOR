package com.running.app.grabacion;

import static com.running.app.grabacion.RecorridoTest.punto;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.registro.ActividadTcx;
import com.running.registro.BloquePlan;
import com.running.registro.LectorTcx;
import com.running.registro.SesionPlan;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GuiaYAvisosTest {

    /** 10 min suave + 3 × 1 km a 4:50–5:00 con 2 min de pausa. */
    private static SesionPlan sesion() {
        return new SesionPlan("c1-s1-d1", 1, 1, "CALIDAD", null, "INTERVALOS_LARGOS", 2, 30, 6, List.of(
                new BloquePlan(2, 10.0, null, 1, null, null, 370, 400, null, null),
                new BloquePlan(4, null, 1.0, 3, 1, 2.0, 290, 300, 420, 450)));
    }

    @Test
    void expandeRepeticionesYPausas() {
        List<GuiaSesion.Paso> p = GuiaSesion.expandir(sesion());
        assertEquals(6, p.size()); // suave, km, pausa, km, pausa, km
        assertEquals(List.of(false, false, true, false, true, false), p.stream().map(GuiaSesion.Paso::pausa).toList());
        assertEquals(600, p.get(0).segundos(), 1e-9);
        assertEquals(1000, p.get(1).metros(), 1e-9);
        assertEquals(120, p.get(2).segundos(), 1e-9);
        assertEquals(4, p.get(5).numero());
    }

    @Test
    void diceCadaPasoYLaSesionCompleta() {
        GuiaSesion g = new GuiaSesion(sesion());
        assertEquals("Bloque 1 de 4: 10 minutos a 6 10 a 6 40", g.avanzar(0, 0));
        assertNull(g.avanzar(300, 800));
        assertEquals("Bloque 2 de 4: 1 kilómetro a 4 50 a 5 00", g.avanzar(600, 1600));
        assertTrue(g.estado(700, 2000).startsWith("Bloque 2/4 · 1 km a 4:50–5:00 · faltan 600 m"), g.estado(700, 2000));
        assertEquals("Pausa: 2 minutos", g.avanzar(900, 2600));
        assertNull(g.avanzar(1000, 2800));
        assertEquals("Bloque 3 de 4: 1 kilómetro a 4 50 a 5 00", g.avanzar(1020, 2900));
        g.avanzar(1400, 3900);
        g.avanzar(1520, 4200);
        assertEquals("Sesión completa", g.avanzar(1900, 5200));
        assertNull(g.avanzar(2000, 5500));
        assertEquals("Sesión completa", g.estado(2000, 5500));
    }

    @Test
    void sinSesionNoHayGuia() {
        GuiaSesion g = new GuiaSesion(null);
        assertNull(g.avanzar(0, 0));
        assertNull(g.estado(0, 0));
    }

    @Test
    void avisoCadaKmConLosDatosEnOrden() {
        Recorrido r = RecorridoTest.correr(340); // 1020 m
        AvisosVoz a = new AvisosVoz(ConfigVoz.porDefecto());
        assertEquals("5 minutos 40. 1,02 kilómetros. Ritmo de la vuelta 5 33", a.avanzar(r, 340, null));
        assertNull(a.avanzar(r, 341, null));
    }

    @Test
    void kmYMinutosALaVezDicenUnaSolaVez() {
        Recorrido r = RecorridoTest.correr(340);
        AvisosVoz a = new AvisosVoz(new ConfigVoz(1.0, 5, List.of(ConfigVoz.Dato.FC, ConfigVoz.Dato.TIEMPO), true));
        assertEquals("5 minutos 40. Pulso 160", a.avanzar(r, 340, 160));
        assertNull(a.avanzar(r, 341, 160));
        // Sin banda, la FC se saltea
        assertEquals("10 minutos", a.avanzar(r, 600, null));
    }

    @Test
    void sinDatosElegidosNoDiceNada() {
        AvisosVoz a = new AvisosVoz(new ConfigVoz(1.0, null, List.of(), true));
        assertNull(a.avanzar(RecorridoTest.correr(400), 400, null));
    }

    @Test
    void fcDeLaBanda() {
        assertEquals(72, FcBluetooth.leer(new byte[]{0, 72}));
        assertNull(FcBluetooth.leer(new byte[]{1, (byte) 44, 1})); // 300: imposible
        assertEquals(180, FcBluetooth.leer(new byte[]{1, (byte) 180, 0}));
        assertNull(FcBluetooth.leer(new byte[]{1, 72}));
        assertNull(FcBluetooth.leer(new byte[]{0, 0}));
        assertNull(FcBluetooth.leer(null));
    }

    @Test
    void elDiarioSeRearma(@TempDir Path dir) throws Exception {
        File f = dir.resolve("grabacion.txt").toFile();
        DiarioGrabacion d = new DiarioGrabacion(f);
        d.empezar(7, "c7-s1-d2", false, false, null);
        Recorrido original = new Recorrido();
        for (int s = 0; s <= 200; s++) {
            PuntoGps p = punto(s, s * 3.0, s % 2 == 0 ? 150 : null);
            if (original.agregar(p)) d.punto(p);
            if (s == 100) {
                original.pausar();
                d.pausa();
                original.seguir();
                d.seguir();
            }
        }
        d.cerrar();
        // La app murió escribiendo una línea
        Files.write(f.toPath(), "P,1764700300000,-34.59".getBytes(java.nio.charset.StandardCharsets.UTF_8),
                java.nio.file.StandardOpenOption.APPEND);
        DiarioGrabacion.Rearmado r = new DiarioGrabacion(f).leer();
        assertEquals(7, r.cicloId());
        assertEquals("c7-s1-d2", r.idSesion());
        assertEquals(original.metros(), r.recorrido().metros(), 0.5);
        assertEquals(original.segundos(), r.recorrido().segundos(), 1e-9);
        assertEquals(original.marcas().size(), r.recorrido().marcas().size());

        DiarioGrabacion seguir = new DiarioGrabacion(f);
        seguir.continuar();
        seguir.punto(punto(300, 900, null));
        seguir.cerrar();
        assertEquals(original.marcas().size() + 1, new DiarioGrabacion(f).leer().recorrido().marcas().size());
    }

    @Test
    void puntosDelTcxParaElMapa() {
        List<double[]> p = PuntosTcx.leer(EscritorTcx.escribir(RecorridoTest.correr(10)));
        assertEquals(11, p.size());
        assertEquals(-34.6, p.get(0)[0], 1e-6);
        assertEquals(-58.4, p.get(0)[1], 1e-6);
    }

    @Test
    void lasSuavesSeGrabanPorKm() {
        SesionPlan s = sesion();
        SesionPlan fundacion = new SesionPlan(s.id(), 1, 1, "RODAJE", null, "FUNDACION", 1, 40, 6, List.of(
                new BloquePlan(2, 5.0, null, 1, null, null, 370, 400, null, null),
                new BloquePlan(2, 30.0, null, 1, null, null, 370, 400, null, null),
                new BloquePlan(2, 5.0, null, 1, null, null, 370, 400, null, null)));
        SesionPlan recuperacion = new SesionPlan(s.id(), 1, 1, "RODAJE", null, "RECUPERACION", 1, 40, 6, List.of(
                new BloquePlan(2, 20.0, null, 1, null, null, 370, 400, null, null),
                new BloquePlan(2, 20.0, null, 1, null, null, 370, 400, null, null)));
        SesionPlan cortas = new SesionPlan(s.id(), 1, 1, "CALIDAD", null, "SERIES_CORTAS", 1, 40, 6, s.bloques());
        assertFalse(new GuiaSesion(fundacion).porBloques());
        assertFalse(new GuiaSesion(recuperacion).porBloques());
        assertTrue(new GuiaSesion(cortas).porBloques());
    }

    @Test
    void conBloquesCortaUnaVueltaPorPasoYLaLargaPorKm(@TempDir Path dir) throws Exception {
        GuiaSesion g = new GuiaSesion(sesion());
        assertTrue(g.porBloques());
        SesionPlan s = sesion();
        SesionPlan larga = new SesionPlan(s.id(), 1, 1, "LARGA", null, "LARGA", 1, 90, 15, List.of(
                new BloquePlan(2, 30.0, null, 1, null, null, 370, 400, null, null),
                new BloquePlan(2, 60.0, null, 1, null, null, 370, 400, null, null)));
        assertFalse(new GuiaSesion(larga).porBloques());
        assertFalse(new GuiaSesion(null).porBloques());

        // Lo que hace el servicio: la guía avanza y, si cambia de paso, corta la vuelta (y lo anota en el diario)
        File f = dir.resolve("grabacion.txt").toFile();
        DiarioGrabacion d = new DiarioGrabacion(f);
        d.empezar(7, s.id(), true, false, null);
        Recorrido r = new Recorrido();
        r.cortarPorBloques();
        for (int t = 0; t <= 2000; t++) {
            PuntoGps p = punto(t, t * 3.0, null);
            if (r.agregar(p)) d.punto(p);
            if (g.avanzar(r.segundos(), r.metros()) != null) {
                r.cortarVuelta(g.enPausa());
                d.vuelta(g.enPausa());
            }
        }
        d.cerrar();
        // 10 min, 1 km, pausa 2 min, 1 km, pausa, 1 km y lo que se corrió después de la sesión
        List<Recorrido.Vuelta> v = r.vueltas();
        assertEquals(7, v.size());
        assertEquals(600, v.get(0).segundos(), 1);
        assertEquals(1000, v.get(1).metros(), 3);
        assertEquals(120, v.get(2).segundos(), 1);
        assertTrue(v.get(2).descanso());
        assertFalse(v.get(3).descanso());
        assertTrue(v.get(4).descanso());
        assertFalse(v.get(6).descanso());

        ActividadTcx a = LectorTcx.leer(EscritorTcx.escribir(r));
        assertEquals(7, a.detalle().vueltas().size());
        assertEquals("Resting", a.detalle().vueltas().get(2).intensidad());
        assertEquals("Active", a.detalle().vueltas().get(3).intensidad());

        Recorrido rearmado = new DiarioGrabacion(f).leer().recorrido();
        assertFalse(rearmado.porKm());
        assertEquals(7, rearmado.vueltas().size());
        assertTrue(rearmado.vueltas().get(4).descanso());
    }
}
