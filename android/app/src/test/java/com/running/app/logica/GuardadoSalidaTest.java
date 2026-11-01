package com.running.app.logica;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.registro.ActividadTcx;
import com.running.registro.RegistroArchivo;
import com.running.registro.RegistroMutable;
import com.running.registro.SalidaRegistro;

import java.util.List;

import org.junit.jupiter.api.Test;

class GuardadoSalidaTest {

    private static RegistroArchivo vacio() {
        return new RegistroArchivo(RegistroArchivo.FORMATO, RegistroArchivo.VERSION, List.of());
    }

    private static ActividadTcx actividad(String inicio) {
        return new ActividadTcx(inicio, inicio, 1807, 3934, 139, 339, 4346);
    }

    @Test
    void guardaYDevuelveNuevo() {
        RegistroArchivo original = vacio();
        SalidaRegistro s = RegistroMutable.desdeTcx(actividad("2026-10-30T08:10:16.000Z"), "c1-s1", 4, "Bien");
        RegistroArchivo nuevo = GuardadoSalida.guardar(original, s);
        assertEquals(1, nuevo.salidas().size());
        assertEquals("c1-s1", nuevo.salidas().get(0).idPlan());
        assertTrue(original.salidas().isEmpty(), "el registro original no se modifica");
    }

    @Test
    void extraSinIdPlan() {
        SalidaRegistro s = RegistroMutable.manual("u-1", "2026-11-01T00:00:00", 1800, 4000, null, null, null);
        RegistroArchivo nuevo = GuardadoSalida.guardar(vacio(), s);
        assertNull(nuevo.salidas().get(0).idPlan());
        assertEquals("manual", nuevo.salidas().get(0).origen());
    }

    @Test
    void dosActividadesMismoDia_quedanLasDos() {
        SalidaRegistro a = RegistroMutable.desdeTcx(actividad("2026-10-30T08:10:16.000Z"), "c1-s1", null, null);
        SalidaRegistro b = RegistroMutable.desdeTcx(actividad("2026-10-30T18:00:00.000Z"), null, null, null);
        RegistroArchivo r = GuardadoSalida.guardar(GuardadoSalida.guardar(vacio(), a), b);
        assertEquals(2, r.salidas().size());
    }

    @Test
    void mismoArchivoDosVecesNoDuplica() {
        SalidaRegistro a = RegistroMutable.desdeTcx(actividad("2026-10-30T08:10:16.000Z"), "c1-s1", null, null);
        RegistroArchivo r = GuardadoSalida.guardar(GuardadoSalida.guardar(vacio(), a), a);
        assertEquals(1, r.salidas().size());
    }

    @Test
    void guardarDesvinculando_dejaLaSalidaComoExtra() {
        SalidaRegistro vinculada = RegistroMutable.desdeTcx(actividad("2026-10-30T08:10:16.000Z"), "c1-s1", 4, "Bien");
        RegistroArchivo r = GuardadoSalida.guardar(vacio(), vinculada);
        SalidaRegistro extra = RegistroMutable.desdeTcx(actividad("2026-10-30T08:10:16.000Z"), null, null, null);

        // guardar a secas conserva el vínculo; guardarDesvinculando lo quita
        assertEquals("c1-s1", GuardadoSalida.guardar(r, extra).salidas().get(0).idPlan());
        RegistroArchivo desvinculado = GuardadoSalida.guardarDesvinculando(r, extra);
        assertEquals(1, desvinculado.salidas().size());
        assertNull(desvinculado.salidas().get(0).idPlan());
    }

    @Test
    void guardarDesvinculando_tambienValida() {
        SalidaRegistro sinTiempo = new SalidaRegistro("x", null, "2026-11-01T00:00:00", 0, 4000, null, null, null, null, null, "manual", null);
        assertThrows(IllegalArgumentException.class, () -> GuardadoSalida.guardarDesvinculando(vacio(), sinTiempo));
    }

    @Test
    void rechazaLoInvalido() {
        SalidaRegistro sinTiempo = new SalidaRegistro("x", null, "2026-11-01T00:00:00", 0, 4000, null, null, null, null, null, "manual", null);
        SalidaRegistro sinDistancia = new SalidaRegistro("x", null, "2026-11-01T00:00:00", 60, 0, null, null, null, null, null, "manual", null);
        SalidaRegistro sinId = new SalidaRegistro(" ", null, "2026-11-01T00:00:00", 60, 100, null, null, null, null, null, "manual", null);
        SalidaRegistro comoMal = new SalidaRegistro("x", null, "2026-11-01T00:00:00", 60, 100, null, null, null, 6, null, "manual", null);
        for (SalidaRegistro s : List.of(sinTiempo, sinDistancia, sinId, comoMal)) {
            assertThrows(IllegalArgumentException.class, () -> GuardadoSalida.guardar(vacio(), s));
        }
    }
}
