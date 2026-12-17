package com.running.service.datos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.model.Usuario;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UsuarioRepoTest {

    /** Una base con el esquema de antes de los perfiles (versión 2), con un dato en cada tabla raíz. */
    private static void baseSinPerfiles(Path archivo) throws Exception {
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + archivo); Statement st = c.createStatement()) {
            st.execute("CREATE TABLE perfil (id INTEGER PRIMARY KEY CHECK (id = 1), fcu INTEGER NOT NULL,"
                    + " ritmos_json TEXT NOT NULL, perfil TEXT NOT NULL DEFAULT 'SPEEDSTER')");
            st.execute("INSERT INTO perfil VALUES (1, 185, 'null', 'ENDURANCE_MONSTER')");
            st.execute("CREATE TABLE ciclo (id INTEGER PRIMARY KEY AUTOINCREMENT, distancia TEXT NOT NULL, carrera TEXT NOT NULL,"
                    + " nivel INTEGER NOT NULL, dias INTEGER NOT NULL, inicio TEXT NOT NULL, bloques_json TEXT NOT NULL,"
                    + " avisos_json TEXT NOT NULL)");
            st.execute("INSERT INTO ciclo VALUES (7, 'K10', '', 3, 4, '2026-11-02', '[]', '[]')");
            st.execute("CREATE TABLE salida_hecha (id TEXT PRIMARY KEY, ciclo_id INTEGER, id_plan TEXT,"
                    + " inicio TEXT NOT NULL, segundos INTEGER NOT NULL, metros INTEGER NOT NULL, fc_media INTEGER,"
                    + " calorias INTEGER, pasos INTEGER, como_termine INTEGER, nota TEXT, origen TEXT NOT NULL,"
                    + " id_actividad TEXT, detalle TEXT, zapatilla_id TEXT)");
            st.execute("INSERT INTO salida_hecha (id, inicio, segundos, metros, origen)"
                    + " VALUES ('h1', '2026-11-03T08:00:00', 1800, 5000, 'tcx')");
            st.execute("CREATE TABLE anotacion_sesion (id_plan TEXT PRIMARY KEY, ciclo_id INTEGER,"
                    + " como_llegue INTEGER, como_termine INTEGER, nota TEXT)");
            st.execute("INSERT INTO anotacion_sesion VALUES ('c7-s1', 7, 3, 3, 'bien')");
            st.execute("CREATE TABLE marca (km REAL PRIMARY KEY, ritmo_seg_km INTEGER NOT NULL)");
            st.execute("INSERT INTO marca VALUES (10, 369)");
            st.execute("CREATE TABLE zapatilla (id TEXT PRIMARY KEY, marca TEXT NOT NULL, modelo TEXT NOT NULL,"
                    + " usos TEXT NOT NULL, km_maximos REAL NOT NULL, km_previos REAL NOT NULL DEFAULT 0)");
            st.execute("INSERT INTO zapatilla VALUES ('z1', 'Asics', 'Novablast', 'RODAJE', 700, 0)");
            st.execute("PRAGMA user_version = " + Migracion.VERSION);
        }
    }

    private static long copias(Path dir) throws Exception {
        try (var archivos = Files.list(dir)) {
            return archivos.filter(p -> p.getFileName().toString().startsWith("running.db.antes-de-perfiles-")).count();
        }
    }

    private static List<Long> usuarios(Database db, String tabla) throws Exception {
        try (Statement st = db.conexion().createStatement();
             ResultSet rs = st.executeQuery("SELECT usuario_id FROM " + tabla)) {
            List<Long> ids = new java.util.ArrayList<>();
            while (rs.next()) ids.add(rs.getLong(1));
            return ids;
        }
    }

    @Test
    void migraBaseViejaAlPrimerPerfil(@TempDir Path dir) throws Exception {
        baseSinPerfiles(dir.resolve("running.db"));
        try (Database db = DatosPrueba.abrir(dir)) {
            for (String tabla : new String[]{"perfil", "ciclo", "salida_hecha", "anotacion_sesion", "marca", "zapatilla"}) {
                assertEquals(List.of(1L), usuarios(db, tabla), tabla);
            }
            assertEquals(List.of(new Usuario(1, "Franco")), new UsuarioRepo(db).listar());
            try (Statement st = db.conexion().createStatement();
                 ResultSet rs = st.executeQuery("SELECT fcu, perfil FROM perfil")) {
                assertTrue(rs.next());
                assertEquals(185, rs.getInt(1));
                assertEquals("ENDURANCE_MONSTER", rs.getString(2));
            }
            assertEquals(369, new CorredorRepo(db, 1).cargar().marcasManual().get(10.0));
        }
        assertEquals(1, copias(dir));
    }

    @Test
    void noVuelveACopiarAlReabrir(@TempDir Path dir) throws Exception {
        baseSinPerfiles(dir.resolve("running.db"));
        try (Database db = DatosPrueba.abrir(dir)) {
            assertEquals(1, new UsuarioRepo(db).listar().size());
        }
        try (Database db = DatosPrueba.abrir(dir)) {
            assertEquals(1, new UsuarioRepo(db).listar().size());
        }
        assertEquals(1, copias(dir));
    }

    @Test
    void baseNuevaTieneUnPerfil(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            assertEquals(List.of(new Usuario(1, "Franco")), new UsuarioRepo(db).listar());
            assertEquals(List.of(1L), usuarios(db, "perfil"));
        }
        // Una base nueva no tiene datos que proteger: no se copia
        assertEquals(0, copias(dir));
    }

    @Test
    void crearYRenombrar(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            UsuarioRepo repo = new UsuarioRepo(db);
            Usuario ana = repo.crear("  Ana ");
            assertEquals("Ana", ana.nombre());
            repo.renombrar(ana.id(), " Anita ");
            assertEquals(List.of(new Usuario(1, "Franco"), new Usuario(ana.id(), "Anita")), repo.listar());
            assertThrows(IllegalArgumentException.class, () -> repo.crear("   "));
            assertThrows(IllegalArgumentException.class, () -> repo.crear(null));
            assertThrows(IllegalArgumentException.class, () -> repo.renombrar(ana.id(), ""));
            assertEquals(2, repo.listar().size());
        }
    }

    @Test
    void esPrimeroEsElDeIdMasBajo(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            UsuarioRepo repo = new UsuarioRepo(db);
            Usuario ana = repo.crear("Ana");
            assertTrue(repo.esPrimero(1));
            assertFalse(repo.esPrimero(ana.id()));
        }
    }
}
