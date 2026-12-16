package com.running.app.logica;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.registro.ActividadTcx;
import com.running.registro.AnotacionSesion;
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

    @Test
    void borrar_dejaLaSalidaMarcadaYFueraDeLasVigentes() {
        SalidaRegistro s = RegistroMutable.desdeTcx(actividad("2026-10-30T08:10:16.000Z"), "c1-s1", 4, "Bien");
        RegistroArchivo r = GuardadoSalida.guardar(vacio(), s);

        RegistroArchivo borrado = GuardadoSalida.borrar(r, s.id());

        assertEquals(1, borrado.salidas().size());
        assertTrue(borrado.salidas().get(0).estaBorrada());
        assertTrue(borrado.vigentes().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> GuardadoSalida.borrar(r, "otra"));
    }

    @Test
    void corregir_mantieneLaMismaIdYNoCreaOtra() {
        SalidaRegistro s = RegistroMutable.desdeTcx(actividad("2026-10-30T08:10:16.000Z"), "c1-s1", 4, "Bien");
        RegistroArchivo r = GuardadoSalida.guardar(vacio(), s);
        SalidaRegistro c = RegistroMutable.corregida(s, "2026-10-30", 1900, 4100, null, 3, null);

        RegistroArchivo nuevo = GuardadoSalida.corregir(r, c);

        assertEquals(1, nuevo.salidas().size());
        assertEquals(s.id(), nuevo.salidas().get(0).id());
        assertEquals(1900, nuevo.salidas().get(0).segundos());
        assertNull(nuevo.salidas().get(0).idPlan());
        assertNull(nuevo.salidas().get(0).nota());
        assertEquals(1807, r.salidas().get(0).segundos(), "el registro original no se modifica");
    }

    @Test
    void salidaSinComoTermineNiNota_usaLaAnotacionDeLaSesion() {
        RegistroArchivo r = RegistroMutable.anotar(vacio(), new AnotacionSesion("c1-s1", 5, 4, "con viento"));
        SalidaRegistro s = RegistroMutable.desdeTcx(actividad("2026-10-30T08:10:16.000Z"), "c1-s1", null, null);

        SalidaRegistro guardada = GuardadoSalida.guardar(r, s).salidas().get(0);

        assertEquals(4, guardada.comoTermine());
        assertEquals("con viento", guardada.nota());
    }

    @Test
    void lasDeLaSalidaGananALasDeLaAnotacion_yActualizanLaAnotacion() {
        RegistroArchivo r = RegistroMutable.anotar(vacio(), new AnotacionSesion("c1-s1", 5, 4, "con viento"));
        SalidaRegistro s = RegistroMutable.desdeTcx(actividad("2026-10-30T08:10:16.000Z"), "c1-s1", 2, "dura");

        RegistroArchivo nuevo = GuardadoSalida.guardar(r, s);

        assertEquals(2, nuevo.salidas().get(0).comoTermine());
        assertEquals("dura", nuevo.salidas().get(0).nota());
        assertEquals(1, nuevo.anotaciones().size());
        assertEquals(new AnotacionSesion("c1-s1", 5, 2, "dura"), nuevo.anotaciones().get(0));
    }

    @Test
    void salidaCompletaSinAnotacionPrevia_creaLaAnotacion() {
        RegistroArchivo nuevo = GuardadoSalida.guardar(vacio(),
                RegistroMutable.desdeTcx(actividad("2026-10-30T08:10:16.000Z"), "c1-s1", 3, null));
        assertEquals(new AnotacionSesion("c1-s1", null, 3, null), nuevo.anotaciones().get(0));
    }

    @Test
    void salidaExtra_noTocaLasAnotaciones() {
        RegistroArchivo r = RegistroMutable.anotar(vacio(), new AnotacionSesion("c1-s1", 5, 4, "x"));
        RegistroArchivo nuevo = GuardadoSalida.guardarDesvinculando(r,
                RegistroMutable.desdeTcx(actividad("2026-10-30T08:10:16.000Z"), null, null, null));
        assertNull(nuevo.salidas().get(0).comoTermine());
        assertEquals(r.anotaciones(), nuevo.anotaciones());
    }

    @Test
    void corregir_actualizaLaAnotacionDeLaSesionVinculada() {
        SalidaRegistro s = RegistroMutable.desdeTcx(actividad("2026-10-30T08:10:16.000Z"), "c1-s1", 4, "Bien");
        RegistroArchivo r = GuardadoSalida.guardar(vacio(), s);
        SalidaRegistro c = RegistroMutable.corregida(s, "2026-10-30", 1900, 4100, "c1-s1", 2, "cambió");

        RegistroArchivo nuevo = GuardadoSalida.corregir(r, c);

        assertEquals(new AnotacionSesion("c1-s1", null, 2, "cambió"), nuevo.anotaciones().get(0));
    }

    @Test
    void recargarConSinZapatillaElegidaLaSaca() {
        SalidaRegistro conZ = RegistroMutable.conZapatilla(
                RegistroMutable.desdeTcx(actividad("2026-10-30T08:10:16.000Z"), null, null, null), "z1");
        RegistroArchivo r = GuardadoSalida.guardar(vacio(), conZ);
        SalidaRegistro recargada = RegistroMutable.desdeTcx(actividad("2026-10-30T08:10:16.000Z"), null, null, null);
        RegistroArchivo sinElegir = GuardadoSalida.guardar(r, recargada);
        assertEquals("z1", sinElegir.salidas().get(0).idZapatilla(), "reimportar sin elegir conserva la zapatilla");
        RegistroArchivo elegida = GuardadoSalida.conZapatilla(sinElegir, recargada.id(), null);
        assertEquals(1, elegida.salidas().size());
        assertNull(elegida.salidas().get(0).idZapatilla());
        assertEquals("z2", GuardadoSalida.conZapatilla(sinElegir, recargada.id(), "z2").salidas().get(0).idZapatilla());
    }
}
