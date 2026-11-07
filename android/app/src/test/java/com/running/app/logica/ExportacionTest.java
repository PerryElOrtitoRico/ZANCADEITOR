package com.running.app.logica;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.app.datos.Almacen;
import com.running.registro.ActividadTcx;
import com.running.registro.JsonRunning;
import com.running.registro.LectorTcx;
import com.running.registro.PlanArchivo;
import com.running.registro.RegistroArchivo;
import com.running.registro.RegistroMutable;
import com.running.registro.SalidaRegistro;
import com.running.registro.Vinculador;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExportacionTest {

    @TempDir
    Path dir;

    @Test
    void nombreDelArchivo() {
        assertEquals("running-registro-2026-11-01.json", Exportacion.nombreArchivo(LocalDate.of(2026, 11, 1)));
    }

    /** El circuito del celular sin celular: plan de ejemplo + TCX real -> registro guardado -> archivo exportado -> lo lee la PC. */
    @Test
    void elRegistroExportadoLoLeeJsonRunning() throws Exception {
        Almacen almacen = new Almacen(dir);
        String json = new String(Files.readAllBytes(Paths.get("../../docs/registro-sesiones/ejemplos/running-plan.json")), StandardCharsets.UTF_8);
        PlanArchivo plan = JsonRunning.planDeJson(json);
        almacen.guardarPlan(plan);

        ActividadTcx tcx = LectorTcx.leer(Files.readAllBytes(Paths.get("../../src/test/resources/tcx/mi-fitness-resumen.tcx")));
        // Se carga dos veces el mismo archivo: no se duplica.
        for (int i = 0; i < 2; i++) {
            RegistroArchivo r = almacen.registro(plan.cicloId());
            String idPlan = Vinculador.proponer(tcx, plan, r).orElseThrow().id();
            almacen.guardarRegistro(plan.cicloId(), GuardadoSalida.guardar(r, RegistroMutable.desdeTcx(tcx, idPlan, 4, "Se sintió bien")));
        }

        String exportado = Exportacion.contenido(almacen.registro(plan.cicloId()));
        RegistroArchivo leido = JsonRunning.registroDeJson(exportado);

        assertEquals(RegistroArchivo.FORMATO, leido.formato());
        assertEquals(1, leido.salidas().size());
        SalidaRegistro s = leido.salidas().get(0);
        assertEquals("act:2026-10-30T08:10:16.000Z", s.id());
        assertEquals("c1-s1-2026-10-30", s.idPlan());
        assertEquals(1807, s.segundos());
        assertEquals(3934, s.metros());
        assertEquals("tcx", s.origen());
        assertEquals(almacen.registro(plan.cicloId()), leido);
        assertTrue(exportado.endsWith("\n"));
    }

    @Test
    void unaSalidaBorradaSeExportaConLaMarca() {
        SalidaRegistro s = RegistroMutable.manual("u-1", "2026-11-01T09:00:00", 1800, 4000, null, null, null);
        RegistroArchivo r = GuardadoSalida.borrar(GuardadoSalida.guardar(
                new RegistroArchivo(RegistroArchivo.FORMATO, RegistroArchivo.VERSION, java.util.List.of()), s), "u-1");

        RegistroArchivo leido = JsonRunning.registroDeJson(Exportacion.contenido(r));

        assertEquals(1, leido.salidas().size());
        assertTrue(leido.salidas().get(0).estaBorrada());
    }

    @Test
    void sellaCicloYFechaDeExportacion() {
        com.running.registro.RegistroArchivo r = new com.running.registro.RegistroArchivo(
                com.running.registro.RegistroArchivo.FORMATO, 1, java.util.List.of());
        com.running.registro.RegistroArchivo sellado =
                Exportacion.sellar(r, 7, java.time.LocalDateTime.of(2026, 11, 6, 21, 15, 30, 123_000_000));
        org.junit.jupiter.api.Assertions.assertEquals(7L, sellado.cicloId());
        org.junit.jupiter.api.Assertions.assertEquals("2026-11-06T21:15:30", sellado.exportado());
        org.junit.jupiter.api.Assertions.assertEquals(sellado,
                com.running.registro.JsonRunning.registroDeJson(Exportacion.contenido(sellado)));
    }
}
