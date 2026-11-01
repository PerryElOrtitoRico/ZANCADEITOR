package com.running.registro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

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
}
