package com.running.service.datos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.model.PlanGenerado;
import com.running.model.Zonas;
import com.running.registro.JsonRunning;
import com.running.registro.PlanArchivo;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class IntercambioArchivosTest {

    private static final Path EJEMPLO = Path.of("docs/registro-sesiones/ejemplos/running-registro.json");

    @Test
    void exportarPlan_escribeUnPlanQueSeVuelveALeer(@TempDir Path dir) throws Exception {
        PlanGenerado plan = DatosPrueba.plan(7, 1);
        Path destino = dir.resolve("plan.json");
        IntercambioArchivos.exportarPlan(7, plan, Zonas.desdeFcu(170), destino);

        PlanArchivo leido = JsonRunning.planDeJson(Files.readString(destino));
        assertEquals(7, leido.cicloId());
        assertEquals(5, leido.zonasFc().size());
        long salidas = plan.semanas().stream().mapToLong(s -> s.sesiones().size()).sum();
        assertEquals(salidas, leido.sesiones().size());
        // reemplaza uno anterior sin dejar temporales
        IntercambioArchivos.exportarPlan(7, plan, Zonas.desdeFcu(170), destino);
        try (var lista = Files.list(dir)) {
            assertEquals(1, lista.count());
        }
    }

    @Test
    void exportarPlan_carpetaInexistente_esUnErrorLegible(@TempDir Path dir) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () ->
                IntercambioArchivos.exportarPlan(7, DatosPrueba.plan(7, 1), Zonas.desdeFcu(170),
                        dir.resolve("no-existe").resolve("plan.json")));
        assertTrue(e.getMessage().startsWith("No se pudo guardar"));
    }

    @Test
    void importarRegistro_ejemplo(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            RegistroRepo repo = new RegistroRepo(db, 1);
            IntercambioArchivos.Importacion r = IntercambioArchivos.importarRegistro(EJEMPLO, repo);

            assertEquals(2, r.total());
            assertEquals(0, r.omitidas());
            assertEquals(2, r.sinCiclo());
            assertEquals("2 salidas quedaron sin ciclo: su fecha no cae en ninguno de los ciclos guardados.",
                    r.mensaje());
            // sin ciclo que las cubra no se listan por ciclo, pero quedaron guardadas
            try (var st = db.conexion().createStatement(); var rs = st.executeQuery("SELECT COUNT(*) FROM salida_hecha")) {
                rs.next();
                assertEquals(2, rs.getInt(1));
            }
        }
    }

    @Test
    void mensaje() {
        assertEquals("Se importó 1 salida.", new IntercambioArchivos.Importacion(1, 0).mensaje());
        assertEquals("Se importaron 3 salidas. Se omitieron 2 por ser de otro ciclo.",
                new IntercambioArchivos.Importacion(5, 2).mensaje());
        assertEquals("Se omitió 1 salida por ser de otro ciclo.", new IntercambioArchivos.Importacion(1, 1).mensaje());
        assertEquals("El archivo no tiene salidas.", new IntercambioArchivos.Importacion(0, 0).mensaje());
        assertEquals("Se aplicó el borrado de 1 salida.",
                new IntercambioArchivos.Importacion(1, 0, 1, null).mensaje());
        java.util.SortedMap<Long, Integer> uno = new java.util.TreeMap<>(java.util.Map.of(7L, 3));
        assertEquals("Se importaron 3 salidas al ciclo 7.", new IntercambioArchivos.Importacion(3, 0, 0, 0, uno, null).mensaje());
        assertEquals("Se importó 1 salida al ciclo 7. 1 salida quedó sin ciclo: su fecha no cae en ninguno de los"
                + " ciclos guardados.", new IntercambioArchivos.Importacion(2, 0, 0, 1,
                new java.util.TreeMap<>(java.util.Map.of(7L, 1)), null).mensaje());
        assertEquals("Se importaron 5 salidas: 3 al ciclo 7 y 2 al ciclo 8.", new IntercambioArchivos.Importacion(5, 0, 0, 0,
                new java.util.TreeMap<>(java.util.Map.of(7L, 3, 8L, 2)), null).mensaje());
        assertEquals("Se importaron 6 salidas: 1 al ciclo 6, 3 al ciclo 7 y 2 al ciclo 8.",
                new IntercambioArchivos.Importacion(6, 0, 0, 0,
                        new java.util.TreeMap<>(java.util.Map.of(6L, 1, 7L, 3, 8L, 2)), null).mensaje());
        assertEquals("Se importaron 2 salidas. Se aplicó el borrado de 3 salidas. Se omitió 1 salida por ser de otro ciclo.",
                new IntercambioArchivos.Importacion(6, 1, 3, null).mensaje());
    }

    @Test
    void importarRegistro_cuentaLasOmitidasDeOtroCiclo(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            CicloRepo ciclos = new CicloRepo(db, 1);
            PlanGenerado a = DatosPrueba.plan(7, 1);
            PlanGenerado b = DatosPrueba.plan(8, 1);
            ciclos.guardar(a);
            ciclos.guardar(b);
            RegistroRepo repo = new RegistroRepo(db, 1);
            String idA = a.semanas().get(0).sesiones().get(0).id();
            String idB = b.semanas().get(0).sesiones().get(0).id();
            repo.importar(DatosPrueba.registro(DatosPrueba.salida("x", idA, "2026-11-03", 1800)));

            Path archivo = dir.resolve("reg.json");
            Files.writeString(archivo, JsonRunning.aJson(DatosPrueba.registro(
                    DatosPrueba.salida("x", idB, "2026-11-03", 1900),
                    DatosPrueba.salida("y", idB, "2026-11-04", 1800))));
            IntercambioArchivos.Importacion r = IntercambioArchivos.importarRegistro(archivo, repo);

            assertEquals(2, r.total());
            assertEquals(1, r.omitidas());
            assertTrue(r.mensaje().contains("Se omitió 1 salida por ser de otro ciclo"), r.mensaje());
        }
    }

    @Test
    void importarRegistro_archivoInvalido_noCambiaNada(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            RegistroRepo repo = new RegistroRepo(db, 1);
            Path basura = dir.resolve("basura.json");
            Files.writeString(basura, "esto no es json");
            assertThrows(IllegalArgumentException.class, () -> IntercambioArchivos.importarRegistro(basura, repo));
            assertThrows(IllegalArgumentException.class,
                    () -> IntercambioArchivos.importarRegistro(dir.resolve("falta.json"), repo));
            // un plan no es un registro
            Path plan = dir.resolve("plan.json");
            IntercambioArchivos.exportarPlan(7, DatosPrueba.plan(7, 1), Zonas.desdeFcu(170), plan);
            assertThrows(IllegalArgumentException.class, () -> IntercambioArchivos.importarRegistro(plan, repo));
            assertEquals(0, contar(db));
        }
    }

    @Test
    void importarRegistro_fechaInvalida_noImportaNinguna(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            RegistroRepo repo = new RegistroRepo(db, 1);
            Path archivo = dir.resolve("reg.json");
            Files.writeString(archivo, JsonRunning.aJson(DatosPrueba.registro(
                    DatosPrueba.salida("ok", null, "2026-11-03", 1800),
                    DatosPrueba.salida("mala", null, "no-es-fecha", 1800))));
            IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                    () -> IntercambioArchivos.importarRegistro(archivo, repo));
            assertTrue(e.getMessage().contains("mala"), e.getMessage());
            assertEquals(0, contar(db));
        }
    }

    @Test
    void importarDeTextos_importaLosNuevos_yBajaLosViejosYLosRotos(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            RegistroRepo repo = new RegistroRepo(db, 1);
            var salida = DatosPrueba.salida("a", null, "2026-11-03", 1800);
            var nuevo = new com.running.registro.RegistroArchivo(com.running.registro.RegistroArchivo.FORMATO,
                    com.running.registro.RegistroArchivo.VERSION, java.util.List.of(salida), java.util.List.of(), 7L,
                    "2026-11-10T09:00:00");
            var viejo = new com.running.registro.RegistroArchivo(com.running.registro.RegistroArchivo.FORMATO,
                    com.running.registro.RegistroArchivo.VERSION, java.util.List.of(salida), java.util.List.of(), 7L,
                    "2026-11-05T09:00:00");
            var textos = new java.util.LinkedHashMap<String, String>();
            textos.put("zancadeitor-registro-7", JsonRunning.aJson(nuevo));
            // el mismo ciclo, exportado antes que el anterior: se saltea
            textos.put("zancadeitor-registro-7b", JsonRunning.aJson(viejo));
            textos.put("zancadeitor-registro-9", "esto no es json");

            var res = IntercambioArchivos.importarDeTextos(textos, repo);

            assertEquals(3, res.size());
            assertEquals(1, res.get(0).importacion().total());
            assertEquals(null, res.get(0).omitido());
            assertTrue(res.get(1).omitido().contains("más viejo"), res.get(1).omitido());
            assertEquals(null, res.get(1).importacion());
            assertTrue(res.get(2).omitido().startsWith("no sirve"), res.get(2).omitido());
            assertEquals(1, contar(db));

            // otra vez lo mismo: ya estaba importado
            var segunda = IntercambioArchivos.importarDeTextos(java.util.Map.of("zancadeitor-registro-7",
                    textos.get("zancadeitor-registro-7")), repo);
            assertEquals("ya estaba importado", segunda.get(0).omitido());
        }
    }

    private static int contar(Database db) throws Exception {
        try (var st = db.conexion().createStatement(); var rs = st.executeQuery("SELECT COUNT(*) FROM salida_hecha")) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
