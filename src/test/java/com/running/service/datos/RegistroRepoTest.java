package com.running.service.datos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.model.PlanGenerado;
import com.running.registro.AnotacionSesion;
import com.running.registro.RegistroArchivo;
import com.running.registro.SalidaRegistro;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RegistroRepoTest {

    private static String idPrimeraSesion(PlanGenerado plan) {
        return plan.semanas().get(0).sesiones().get(0).id();
    }

    @Test
    void registro_reimportarNoDuplica(@TempDir Path dir) throws Exception {
        PlanGenerado plan = DatosPrueba.plan(7, 1);
        String idPlan = idPrimeraSesion(plan);
        String fecha = plan.semanas().get(0).semana().lunes().toString();
        try (Database db = DatosPrueba.abrir(dir)) {
            new CicloRepo(db, 1).guardar(plan);
            RegistroRepo repo = new RegistroRepo(db, 1);
            repo.importar(DatosPrueba.registro(DatosPrueba.salida("a", idPlan, fecha, 1800),
                    DatosPrueba.salida("b", null, fecha, 1200)));
            assertEquals(2, repo.listar(7).size());
            // Reimportar el mismo archivo con un dato corregido reemplaza, no duplica
            repo.importar(DatosPrueba.registro(DatosPrueba.salida("a", idPlan, fecha, 1900)));
            List<SalidaRegistro> salidas = repo.listar(7);
            assertEquals(2, salidas.size());
            assertEquals(1900, salidas.stream().filter(s -> s.id().equals("a")).findFirst().orElseThrow().segundos());
        }
    }

    @Test
    void importarNoPisaOtrosCiclos(@TempDir Path dir) throws Exception {
        PlanGenerado uno = DatosPrueba.plan(7, 1);
        PlanGenerado otro = DatosPrueba.plan(8, 1);
        String idUno = idPrimeraSesion(uno);
        String idOtro = idPrimeraSesion(otro);
        String fecha = uno.semanas().get(0).semana().lunes().toString();
        try (Database db = DatosPrueba.abrir(dir)) {
            CicloRepo ciclos = new CicloRepo(db, 1);
            ciclos.guardar(uno);
            ciclos.guardar(otro);
            RegistroRepo repo = new RegistroRepo(db, 1);
            repo.importar(DatosPrueba.registro(DatosPrueba.salida("a", idUno, fecha, 1800)));
            // Un archivo del otro ciclo no borra lo del primero, ni reemplaza una salida que ya es del primero
            repo.importar(DatosPrueba.registro(DatosPrueba.salida("b", idOtro, fecha, 1500),
                    DatosPrueba.salida("a", idOtro, fecha, 999)));
            assertEquals(List.of("a"), repo.listar(7).stream().map(SalidaRegistro::id).toList());
            assertEquals(1800, repo.listar(7).get(0).segundos());
            assertEquals(List.of("b"), repo.listar(8).stream().map(SalidaRegistro::id).toList());
        }
    }

    @Test
    void borrar_conservaLoHecho(@TempDir Path dir) throws Exception {
        PlanGenerado plan = DatosPrueba.plan(7, 1);
        String fecha = plan.semanas().get(0).semana().lunes().toString();
        try (Database db = DatosPrueba.abrir(dir)) {
            CicloRepo ciclos = new CicloRepo(db, 1);
            RegistroRepo registro = new RegistroRepo(db, 1);
            ciclos.guardar(plan);
            registro.importar(DatosPrueba.registro(DatosPrueba.salida("a", idPrimeraSesion(plan), fecha, 1800)));
            ciclos.borrar(7);
            try (var st = db.conexion().createStatement();
                 var rs = st.executeQuery("SELECT COUNT(*), COUNT(ciclo_id) FROM salida_hecha")) {
                rs.next();
                assertEquals(1, rs.getInt(1));
                assertEquals(0, rs.getInt(2));
            }
        }
    }

    @Test
    void importarCuentaLasOmitidas(@TempDir Path dir) throws Exception {
        PlanGenerado uno = DatosPrueba.plan(7, 1);
        PlanGenerado otro = DatosPrueba.plan(8, 1);
        String fecha = uno.semanas().get(0).semana().lunes().toString();
        try (Database db = DatosPrueba.abrir(dir)) {
            new CicloRepo(db, 1).guardar(uno);
            new CicloRepo(db, 1).guardar(otro);
            RegistroRepo repo = new RegistroRepo(db, 1);
            assertEquals(0, repo.importar(DatosPrueba.registro(
                    DatosPrueba.salida("a", idPrimeraSesion(uno), fecha, 1800))).omitidas());
            assertEquals(1, repo.importar(DatosPrueba.registro(
                    DatosPrueba.salida("a", idPrimeraSesion(otro), fecha, 999),
                    DatosPrueba.salida("b", idPrimeraSesion(otro), fecha, 999))).omitidas());
        }
    }

    @Test
    void regenerar_noBorraLoHecho(@TempDir Path dir) throws Exception {
        PlanGenerado plan = DatosPrueba.plan(7, 1);
        String fecha = plan.semanas().get(0).semana().lunes().toString();
        try (Database db = DatosPrueba.abrir(dir)) {
            CicloRepo ciclos = new CicloRepo(db, 1);
            RegistroRepo registro = new RegistroRepo(db, 1);
            ciclos.guardar(plan);
            registro.importar(DatosPrueba.registro(
                    DatosPrueba.salida("a", idPrimeraSesion(plan), fecha, 1800),
                    DatosPrueba.salida("b", null, fecha, 1200)));
            List<SalidaRegistro> antes = registro.listar(7);
            assertEquals(2, antes.size());

            ciclos.guardar(DatosPrueba.plan(7, 2));
            assertEquals(antes, registro.listar(7));
        }
    }

    @Test
    void importar_unaBorradaEliminaLaSalidaYSeCuenta(@TempDir Path dir) throws Exception {
        PlanGenerado plan = DatosPrueba.plan(7, 1);
        String fecha = plan.semanas().get(0).semana().lunes().toString();
        try (Database db = DatosPrueba.abrir(dir)) {
            new CicloRepo(db, 1).guardar(plan);
            RegistroRepo repo = new RegistroRepo(db, 1);
            repo.importar(DatosPrueba.registro(DatosPrueba.salida("a", idPrimeraSesion(plan), fecha, 1800),
                    DatosPrueba.salida("b", null, fecha, 1200)));
            assertEquals(2, repo.listar(7).size());

            SalidaRegistro a = DatosPrueba.salida("a", idPrimeraSesion(plan), fecha, 1800);
            SalidaRegistro aBorrada = new SalidaRegistro(a.id(), a.idPlan(), a.inicio(), a.segundos(), a.metros(),
                    a.fcMedia(), null, null, null, null, a.origen(), null, true);
            RegistroRepo.Resultado r = repo.importar(DatosPrueba.registro(aBorrada,
                    new SalidaRegistro("nunca-estuvo", null, a.inicio(), 600, 1000, null, null, null, null, null,
                            "manual", null, true)));

            assertEquals(2, r.borradas());
            assertEquals(0, r.omitidas());
            assertEquals(List.of("b"), repo.listar(7).stream().map(SalidaRegistro::id).toList());
            try (var st = db.conexion().createStatement();
                 var rs = st.executeQuery("SELECT COUNT(*) FROM salida_hecha WHERE id IN ('a', 'nunca-estuvo')")) {
                rs.next();
                assertEquals(0, rs.getInt(1));
            }
        }
    }

    @Test
    void unaExtraYaGuardada_conservaSuCicloAlActualizarse(@TempDir Path dir) throws Exception {
        PlanGenerado uno = DatosPrueba.plan(7, 1);
        String fecha = uno.semanas().get(0).semana().lunes().toString();
        try (Database db = DatosPrueba.abrir(dir)) {
            CicloRepo ciclos = new CicloRepo(db, 1);
            ciclos.guardar(uno);
            RegistroRepo repo = new RegistroRepo(db, 1);
            repo.importar(DatosPrueba.registro(DatosPrueba.salida("x", null, fecha, 1200)));
            // Aparece un ciclo más nuevo que cubre la misma fecha: por fecha le tocaría el 8, pero ya es del 7
            ciclos.guardar(DatosPrueba.plan(8, 1));

            RegistroRepo.Resultado r = repo.importar(DatosPrueba.registro(DatosPrueba.salida("x", null, fecha, 1500)));

            assertEquals(0, r.omitidas());
            assertEquals(java.util.Map.of(7L, 1), r.porCiclo());
            assertEquals(1500, repo.listar(7).get(0).segundos());
            assertEquals(0, repo.listar(8).size());
        }
    }

    @Test
    void importar_cuentaLasQueQuedanSinCicloYLasDeCadaCiclo(@TempDir Path dir) throws Exception {
        PlanGenerado uno = DatosPrueba.plan(7, 1);
        String fecha = uno.semanas().get(0).semana().lunes().toString();
        try (Database db = DatosPrueba.abrir(dir)) {
            new CicloRepo(db, 1).guardar(uno);
            RegistroRepo repo = new RegistroRepo(db, 1);

            RegistroRepo.Resultado r = repo.importar(DatosPrueba.registro(
                    DatosPrueba.salida("a", idPrimeraSesion(uno), fecha, 1800),
                    DatosPrueba.salida("b", null, fecha, 1200),
                    DatosPrueba.salida("lejos", null, "2020-01-01", 1200)));

            assertEquals(1, r.sinCiclo());
            assertEquals(java.util.Map.of(7L, 2), r.porCiclo());
            assertEquals(0, r.omitidas());
        }
    }

    @Test
    void anotaciones_importarDosVecesNoDuplica(@TempDir Path dir) throws Exception {
        PlanGenerado plan = DatosPrueba.plan(7, 1);
        String idPlan = idPrimeraSesion(plan);
        try (Database db = DatosPrueba.abrir(dir)) {
            new CicloRepo(db, 1).guardar(plan);
            RegistroRepo repo = new RegistroRepo(db, 1);
            RegistroArchivo r = new RegistroArchivo(RegistroArchivo.FORMATO, RegistroArchivo.VERSION, List.of(),
                    List.of(new AnotacionSesion(idPlan, 5, 3, "con viento")));
            repo.importar(r);
            repo.importar(r);
            assertEquals(List.of(new AnotacionSesion(idPlan, 5, 3, "con viento")), repo.listarAnotaciones(7));

            // Una versión corregida reemplaza a la anterior
            repo.importar(new RegistroArchivo(RegistroArchivo.FORMATO, RegistroArchivo.VERSION, List.of(),
                    List.of(new AnotacionSesion(idPlan, 6, null, null))));
            assertEquals(List.of(new AnotacionSesion(idPlan, 6, null, null)), repo.listarAnotaciones(7));
            assertEquals(0, repo.listarAnotaciones(8).size());
        }
    }

    @Test
    void anotaciones_baseExistenteSinLaTablaSeActualiza(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            db.conexion().createStatement().execute("DROP TABLE anotacion_sesion");
        }
        PlanGenerado plan = DatosPrueba.plan(7, 1);
        try (Database db = DatosPrueba.abrir(dir)) {
            new CicloRepo(db, 1).guardar(plan);
            RegistroRepo repo = new RegistroRepo(db, 1);
            repo.importar(new RegistroArchivo(RegistroArchivo.FORMATO, RegistroArchivo.VERSION, List.of(),
                    List.of(new AnotacionSesion(idPrimeraSesion(plan), 4, 4, null))));
            assertEquals(1, repo.listarAnotaciones(7).size());
        }
    }

    @Test
    void notaUnRegistroMasViejoQueElImportado(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            RegistroRepo repo = new RegistroRepo(db, 1);
            var salida = DatosPrueba.salida("a", null, "2026-11-02", 1800);
            var b = new com.running.registro.RegistroArchivo(com.running.registro.RegistroArchivo.FORMATO, 1,
                    java.util.List.of(salida), java.util.List.of(), 5L, "2026-11-05T10:00:00");
            var a = new com.running.registro.RegistroArchivo(com.running.registro.RegistroArchivo.FORMATO, 1,
                    java.util.List.of(salida), java.util.List.of(), 5L, "2026-11-03T10:00:00");
            var otroCiclo = new com.running.registro.RegistroArchivo(com.running.registro.RegistroArchivo.FORMATO, 1,
                    java.util.List.of(salida), java.util.List.of(), 6L, "2026-11-01T10:00:00");

            assertFalse(repo.esMasViejoQueElImportado(a)); // nada importado todavía
            repo.importar(b);
            assertTrue(repo.esMasViejoQueElImportado(a));
            assertFalse(repo.esMasViejoQueElImportado(b));
            assertFalse(repo.esMasViejoQueElImportado(otroCiclo));
            assertFalse(repo.esMasViejoQueElImportado(DatosPrueba.registro(salida))); // archivo viejo, sin fecha

            repo.importar(a); // importado igual: no baja la marca
            assertTrue(repo.esMasViejoQueElImportado(a));
        }
    }

    @Test
    void importar_guardaElDetalleDelTcx(@TempDir Path dir) throws Exception {
        com.running.registro.DetalleTcx detalle = new com.running.registro.DetalleTcx("Running", "RunnerUp", null, 2447,
                10, 52, 51, null, null, List.of(new com.running.registro.VueltaTcx("2026-11-28T20:51:04", 300, 740,
                "Resting", null, null, null, 3, 4), new com.running.registro.VueltaTcx(null, 605, 1609, "Active", null,
                null, null, 16, 14)));
        PlanGenerado plan = DatosPrueba.plan(7, 1);
        String fecha = plan.semanas().get(0).semana().lunes().toString();
        try (Database db = DatosPrueba.abrir(dir)) {
            new CicloRepo(db, 1).guardar(plan);
            RegistroRepo repo = new RegistroRepo(db, 1);
            repo.importar(DatosPrueba.registro(new SalidaRegistro("act:x", null, fecha + "T20:51:02", 2276, 6043, null,
                    null, null, null, null, "tcx", "x", null, detalle), DatosPrueba.salida("m", null, fecha, 1800)));
            List<SalidaRegistro> salidas = repo.listar(7);
            assertEquals(detalle, salidas.stream().filter(s -> s.id().equals("act:x")).findFirst().orElseThrow().detalle());
            assertEquals(null, salidas.stream().filter(s -> s.id().equals("m")).findFirst().orElseThrow().detalle());
        }
    }

    @Test
    void baseVieja_sinColumnaDetalle_seActualiza(@TempDir Path dir) throws Exception {
        try (java.sql.Connection c = java.sql.DriverManager.getConnection("jdbc:sqlite:" + dir.resolve("running.db"));
             java.sql.Statement st = c.createStatement()) {
            st.execute("CREATE TABLE salida_hecha (id TEXT PRIMARY KEY, ciclo_id INTEGER, id_plan TEXT,"
                    + " inicio TEXT NOT NULL, segundos INTEGER NOT NULL, metros INTEGER NOT NULL, fc_media INTEGER,"
                    + " calorias INTEGER, pasos INTEGER, como_termine INTEGER, nota TEXT, origen TEXT NOT NULL,"
                    + " id_actividad TEXT)");
            st.execute("INSERT INTO salida_hecha (id, inicio, segundos, metros, origen) VALUES ('v', '2026-11-02T08:00:00', 1800, 5000, 'manual')");
        }
        try (Database db = DatosPrueba.abrir(dir)) {
            PlanGenerado plan = DatosPrueba.plan(7, 1);
            new CicloRepo(db, 1).guardar(plan);
            try (java.sql.ResultSet rs = db.conexion().createStatement().executeQuery("SELECT id, detalle FROM salida_hecha")) {
                assertTrue(rs.next());
                assertEquals("v", rs.getString(1));
                assertEquals(null, rs.getString(2));
            }
        }
    }

    @Test
    void listarEntreIncluyeExtras(@TempDir Path dir) throws Exception {
        PlanGenerado plan = DatosPrueba.plan(7, 1);
        String idPlan = idPrimeraSesion(plan);
        java.time.LocalDate lunes = plan.semanas().get(0).semana().lunes();
        try (Database db = DatosPrueba.abrir(dir)) {
            new CicloRepo(db, 1).guardar(plan);
            RegistroRepo repo = new RegistroRepo(db, 1);
            repo.importar(DatosPrueba.registro(DatosPrueba.salida("con", idPlan, lunes.toString(), 1800),
                    DatosPrueba.salida("extra", null, lunes.plusDays(1).toString(), 1200),
                    DatosPrueba.salida("sinCiclo", null, "2001-01-05", 1200),
                    DatosPrueba.salida("fuera", null, lunes.plusDays(30).toString(), 1200)));
            List<SalidaRegistro> r = repo.listarEntre(lunes, lunes.plusDays(7));
            assertEquals(List.of("con", "extra"), r.stream().map(SalidaRegistro::id).toList());
            // El límite superior es exclusivo y entran las que no tienen ciclo
            assertEquals(List.of("sinCiclo"), repo.listarEntre(java.time.LocalDate.parse("2001-01-05"),
                    java.time.LocalDate.parse("2001-01-06")).stream().map(SalidaRegistro::id).toList());
        }
    }

    @Test
    void importaYLeeLaZapatilla(@TempDir Path dir) throws Exception {
        PlanGenerado plan = DatosPrueba.plan(7, 1);
        String fecha = plan.semanas().get(0).semana().lunes().toString();
        SalidaRegistro s = new SalidaRegistro("a", null, fecha + "T08:00:00", 1800, 5000, null, null, null, null, null,
                "celular", null, null, null, "zap-1");
        try (Database db = DatosPrueba.abrir(dir)) {
            new CicloRepo(db, 1).guardar(plan);
            RegistroRepo repo = new RegistroRepo(db, 1);
            repo.importar(DatosPrueba.registro(s));
            assertEquals("zap-1", repo.listar(7).get(0).idZapatilla());
        }
    }

    @Test
    void baseViejaSinColumna(@TempDir Path dir) throws Exception {
        PlanGenerado plan = DatosPrueba.plan(7, 1);
        String fecha = plan.semanas().get(0).semana().lunes().toString();
        try (Database db = DatosPrueba.abrir(dir)) {
            new CicloRepo(db, 1).guardar(plan);
            new RegistroRepo(db, 1).importar(DatosPrueba.registro(DatosPrueba.salida("a", null, fecha, 1800)));
            db.conexion().createStatement().execute("ALTER TABLE salida_hecha DROP COLUMN zapatilla_id");
        }
        try (Database db = DatosPrueba.abrir(dir)) {
            assertEquals(null, new RegistroRepo(db, 1).listar(7).get(0).idZapatilla());
        }
    }
}
