package com.running.registro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class RegistroMutableTest {

    private static final ActividadTcx ACTIVIDAD =
            new ActividadTcx("2026-10-30T08:10:16.000Z", "2026-10-30T08:10:16.000Z", 1807, 3934, 139, 339, 4346);
    private static final RegistroArchivo VACIO = new RegistroArchivo("running-registro", 1, List.of());

    @Test
    void mismoArchivo_noDuplica() {
        SalidaRegistro s = RegistroMutable.desdeTcx(ACTIVIDAD, "c1-s1-2026-10-30", 4, "bien");

        RegistroArchivo dos = RegistroMutable.guardar(RegistroMutable.guardar(VACIO, s), s);

        assertEquals(1, dos.salidas().size());
        assertEquals("act:2026-10-30T08:10:16.000Z", dos.salidas().get(0).id());
        assertEquals("tcx", dos.salidas().get(0).origen());
        assertEquals(ACTIVIDAD.id(), dos.salidas().get(0).idActividad());
    }

    @Test
    void actualizaConservandoNota() {
        RegistroArchivo r = RegistroMutable.guardar(VACIO, RegistroMutable.desdeTcx(ACTIVIDAD, "c1-s1-2026-10-30", 4, "bien"));
        ActividadTcx corregida = new ActividadTcx(ACTIVIDAD.id(), ACTIVIDAD.inicio(), 1900, 4100, 141, 350, 4400);

        RegistroArchivo nuevo = RegistroMutable.guardar(r, RegistroMutable.desdeTcx(corregida, null, null, null));

        assertEquals(1, nuevo.salidas().size());
        SalidaRegistro s = nuevo.salidas().get(0);
        assertEquals(1900, s.segundos());
        assertEquals(4100, s.metros());
        assertEquals(141, s.fcMedia());
        assertEquals("c1-s1-2026-10-30", s.idPlan());
        assertEquals(4, s.comoTermine());
        assertEquals("bien", s.nota());
    }

    @Test
    void guardarDesvinculando_dejaIdPlanNulo() {
        RegistroArchivo r = RegistroMutable.guardar(VACIO, RegistroMutable.desdeTcx(ACTIVIDAD, "c1-s1-2026-10-30", 4, "bien"));

        SalidaRegistro s = RegistroMutable.guardarDesvinculando(r,
                RegistroMutable.desdeTcx(ACTIVIDAD, null, null, null)).salidas().get(0);

        assertNull(s.idPlan());
        assertEquals(4, s.comoTermine());
        assertEquals("bien", s.nota());
    }

    @Test
    void guardar_conIdPlanNulo_conservaElVinculo() {
        RegistroArchivo r = RegistroMutable.guardar(VACIO, RegistroMutable.desdeTcx(ACTIVIDAD, "c1-s1-2026-10-30", 4, "bien"));

        SalidaRegistro s = RegistroMutable.guardar(r, RegistroMutable.desdeTcx(ACTIVIDAD, null, null, null))
                .salidas().get(0);

        assertEquals("c1-s1-2026-10-30", s.idPlan());
    }

    @Test
    void guardarDesvinculando_deUnaSalidaNuevaLaAgrega() {
        RegistroArchivo r = RegistroMutable.guardarDesvinculando(VACIO, RegistroMutable.desdeTcx(ACTIVIDAD, null, null, null));
        assertEquals(1, r.salidas().size());
        assertNull(r.salidas().get(0).idPlan());
    }

    @Test
    void conValoresNuevos_pisaLosViejos() {
        RegistroArchivo r = RegistroMutable.guardar(VACIO, RegistroMutable.desdeTcx(ACTIVIDAD, "a", 4, "bien"));

        SalidaRegistro s = RegistroMutable.guardar(r, RegistroMutable.desdeTcx(ACTIVIDAD, "b", 2, "mal")).salidas().get(0);

        assertEquals("b", s.idPlan());
        assertEquals(2, s.comoTermine());
        assertEquals("mal", s.nota());
    }

    @Test
    void manualValida() {
        SalidaRegistro ok = RegistroMutable.manual("u-1", "2026-11-01T09:00:00", 1800, 4000, null, null, null);
        assertEquals("manual", ok.origen());
        assertNull(ok.idActividad());
        assertEquals(1, RegistroMutable.manual("u-1", "2026-11-01T09:00:00", 1800, 4000, null, 1, null).comoTermine());
        assertEquals(5, RegistroMutable.manual("u-1", "2026-11-01T09:00:00", 1800, 4000, null, 5, null).comoTermine());

        assertThrows(IllegalArgumentException.class, () -> RegistroMutable.manual("u-1", "2026-11-01", 0, 4000, null, null, null));
        assertThrows(IllegalArgumentException.class, () -> RegistroMutable.manual("u-1", "2026-11-01", 1800, 0, null, null, null));
        assertThrows(IllegalArgumentException.class, () -> RegistroMutable.manual("u-1", "2026-11-01", 1800, 4000, null, 0, null));
        assertThrows(IllegalArgumentException.class, () -> RegistroMutable.manual("u-1", "2026-11-01", 1800, 4000, null, 6, null));
    }

    @Test
    void borrar_marcaLaSalidaYLaDejaEnElRegistro() {
        RegistroArchivo r = RegistroMutable.guardar(VACIO, RegistroMutable.desdeTcx(ACTIVIDAD, "s1", 4, "bien"));

        RegistroArchivo borrado = RegistroMutable.borrar(r, "act:" + ACTIVIDAD.id());

        assertEquals(1, borrado.salidas().size());
        assertTrue(borrado.salidas().get(0).estaBorrada());
        assertEquals("bien", borrado.salidas().get(0).nota());
        assertTrue(borrado.vigentes().isEmpty());
        assertTrue(!r.salidas().get(0).estaBorrada(), "el registro original no se modifica");
        assertThrows(IllegalArgumentException.class, () -> RegistroMutable.borrar(r, "no-existe"));
    }

    @Test
    void corregida_conservaIdOrigenYDatosDelTcx() {
        SalidaRegistro original = RegistroMutable.desdeTcx(ACTIVIDAD, "s1", 4, "bien");

        SalidaRegistro c = RegistroMutable.corregida(original, "2026-10-30", 1900, 4100, null, null, null);

        assertEquals(original.id(), c.id());
        assertEquals("tcx", c.origen());
        assertEquals(original.idActividad(), c.idActividad());
        assertEquals(original.fcMedia(), c.fcMedia());
        assertEquals(original.inicio(), c.inicio(), "misma fecha: se conserva la hora");
        assertEquals(1900, c.segundos());
        assertEquals(4100, c.metros());
        assertNull(c.idPlan());
        assertNull(c.nota());
        assertEquals("2026-10-29T00:00:00", RegistroMutable.corregida(original, "2026-10-29", 60, 100, null, null, null)
                .inicio());
        assertThrows(IllegalArgumentException.class,
                () -> RegistroMutable.corregida(original, "2026-10-30", 0, 4100, null, null, null));
        assertThrows(IllegalArgumentException.class,
                () -> RegistroMutable.corregida(original, "2026-10-30", 60, 4100, null, 9, null));
    }

    @Test
    void reemplazar_noCreaOtraYNoConservaLoViejo() {
        SalidaRegistro original = RegistroMutable.desdeTcx(ACTIVIDAD, "s1", 4, "bien");
        RegistroArchivo r = RegistroMutable.guardar(VACIO, original);
        SalidaRegistro c = RegistroMutable.corregida(original, "2026-10-30", 1900, 4100, null, null, null);

        RegistroArchivo nuevo = RegistroMutable.reemplazar(r, c);

        assertEquals(1, nuevo.salidas().size());
        assertEquals(c, nuevo.salidas().get(0));
        assertThrows(IllegalArgumentException.class, () -> RegistroMutable.reemplazar(VACIO, c));
    }

    @Test
    void anotar_reemplazaPorIdPlanYNoDuplica() {
        RegistroArchivo r = RegistroMutable.anotar(VACIO, new AnotacionSesion("c1-s1", 5, 3, "primera"));
        r = RegistroMutable.anotar(r, new AnotacionSesion("c1-s2", 2, null, null));
        r = RegistroMutable.anotar(r, new AnotacionSesion("c1-s1", 6, 4, "segunda"));

        assertEquals(2, r.anotaciones().size());
        AnotacionSesion a = r.anotaciones().stream().filter(x -> x.idPlan().equals("c1-s1")).findFirst().orElseThrow();
        assertEquals(new AnotacionSesion("c1-s1", 6, 4, "segunda"), a);
        assertTrue(VACIO.anotaciones().isEmpty(), "el registro original no se modifica");
    }

    @Test
    void anotar_vaciaQuitaLaAnotacion() {
        RegistroArchivo r = RegistroMutable.anotar(VACIO, new AnotacionSesion("c1-s1", 5, 3, "x"));
        r = RegistroMutable.anotar(r, new AnotacionSesion("c1-s1", null, null, " "));
        assertTrue(r.anotaciones().isEmpty());
    }

    @Test
    void anotar_validaLosRangos() {
        assertThrows(IllegalArgumentException.class,
                () -> RegistroMutable.anotar(VACIO, new AnotacionSesion("c1-s1", 7, null, null)));
        assertThrows(IllegalArgumentException.class,
                () -> RegistroMutable.anotar(VACIO, new AnotacionSesion("c1-s1", null, 6, null)));
        assertThrows(IllegalArgumentException.class,
                () -> RegistroMutable.anotar(VACIO, new AnotacionSesion(null, 3, null, null)));
    }

    @Test
    void guardarSalida_conservaLasAnotaciones() {
        RegistroArchivo r = RegistroMutable.anotar(VACIO, new AnotacionSesion("c1-s1", 5, 3, "x"));
        r = RegistroMutable.guardar(r, RegistroMutable.desdeTcx(ACTIVIDAD, "c1-s1", null, null));
        r = RegistroMutable.borrar(r, "act:" + ACTIVIDAD.id());
        assertEquals(1, r.anotaciones().size());
    }

    @Test
    void conFcMedia_laCargaALaSalidaYConservaLoDemas() {
        SalidaRegistro sinFc = RegistroMutable.desdeTcx(new ActividadTcx("x", "2026-11-28T20:51:02", 2276, 6043, null,
                null, null, new DetalleTcx("Running", null, null, null, null, 52, 51, null, null, null)), "c1-s1", 3, "ok");
        SalidaRegistro conFc = RegistroMutable.conFcMedia(sinFc, 167);
        assertEquals(167, conFc.fcMedia());
        assertEquals(sinFc, RegistroMutable.conFcMedia(conFc, null));
        assertThrows(IllegalArgumentException.class, () -> RegistroMutable.conFcMedia(sinFc, 20));
        assertThrows(IllegalArgumentException.class, () -> RegistroMutable.conFcMedia(sinFc, 300));
    }
}
