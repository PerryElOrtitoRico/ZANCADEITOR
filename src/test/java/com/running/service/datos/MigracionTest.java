package com.running.service.datos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.model.Corredor;
import com.running.model.PerfilVelocidad;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MigracionTest {

    /** Una base como la del motor viejo, con un ciclo, tres salidas hechas y dos marcas. */
    private static void baseVieja(Path archivo) throws Exception {
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + archivo); Statement st = c.createStatement()) {
            st.execute("CREATE TABLE perfil (id INTEGER PRIMARY KEY CHECK (id = 1), fcu INTEGER NOT NULL, ritmos_json TEXT NOT NULL)");
            st.execute("INSERT INTO perfil VALUES (1, 172, '{\"2\":420}')");
            st.execute("CREATE TABLE plantilla (id INTEGER PRIMARY KEY CHECK (id = 1), json TEXT NOT NULL)");
            st.execute("INSERT INTO plantilla VALUES (1, '{}')");
            st.execute("CREATE TABLE ciclo (id INTEGER PRIMARY KEY AUTOINCREMENT, distancia TEXT NOT NULL, carrera TEXT NOT NULL,"
                    + " nivel INTEGER NOT NULL, dias INTEGER NOT NULL, fcu INTEGER NOT NULL, hoy TEXT NOT NULL, avisos_json TEXT NOT NULL)");
            st.execute("INSERT INTO ciclo VALUES (1, 'K5', '2027-01-26', 3, 3, 172, '2026-11-02', '[]')");
            st.execute("CREATE TABLE semana (ciclo_id INTEGER NOT NULL, numero INTEGER NOT NULL, lunes TEXT NOT NULL,"
                    + " fase TEXT NOT NULL, recuperacion INTEGER NOT NULL, teoria INTEGER NOT NULL, planilla REAL NOT NULL,"
                    + " balance_baja REAL NOT NULL, PRIMARY KEY (ciclo_id, numero))");
            st.execute("INSERT INTO semana VALUES (1, 1, '2026-11-02', 'BASE', 0, 180, 156, 0.77)");
            st.execute("CREATE TABLE salida_plan (id TEXT PRIMARY KEY, ciclo_id INTEGER NOT NULL, semana INTEGER NOT NULL,"
                    + " orden INTEGER NOT NULL, fecha TEXT NOT NULL, dia_minutos REAL NOT NULL, duro INTEGER NOT NULL,"
                    + " largo INTEGER NOT NULL, carrera INTEGER NOT NULL, tipo TEXT NOT NULL, nivel INTEGER NOT NULL,"
                    + " minutos REAL NOT NULL, minutos_baja REAL NOT NULL)");
            st.execute("CREATE TABLE bloque (salida_id TEXT NOT NULL, orden INTEGER NOT NULL, zona INTEGER NOT NULL,"
                    + " minutos REAL, km REAL, repeticiones INTEGER NOT NULL, zona_pausa INTEGER, minutos_pausa REAL,"
                    + " PRIMARY KEY (salida_id, orden))");
            st.execute("CREATE TABLE salida_hecha (id TEXT PRIMARY KEY, ciclo_id INTEGER, id_plan TEXT, inicio TEXT NOT NULL,"
                    + " segundos INTEGER NOT NULL, metros INTEGER NOT NULL, fc_media INTEGER, calorias INTEGER, pasos INTEGER,"
                    + " como_termine INTEGER, nota TEXT, origen TEXT NOT NULL, id_actividad TEXT)");
            for (int i = 1; i <= 3; i++) {
                st.execute("INSERT INTO salida_hecha VALUES ('h" + i + "', 1, 'c1-s1-2026-11-0" + i + "',"
                        + " '2026-11-0" + i + "T08:00:00', 1800, 5000, NULL, NULL, NULL, NULL, NULL, 'tcx', NULL)");
            }
            st.execute("CREATE TABLE anotacion_sesion (id_plan TEXT PRIMARY KEY, ciclo_id INTEGER, como_llegue INTEGER,"
                    + " como_termine INTEGER, nota TEXT)");
            st.execute("INSERT INTO anotacion_sesion VALUES ('c1-s1-2026-11-03', 1, 3, 3, 'bien')");
            st.execute("CREATE TABLE marca (km REAL PRIMARY KEY, ritmo_seg_km INTEGER NOT NULL)");
            st.execute("INSERT INTO marca VALUES (5, 356), (10, 369)");
            st.execute("CREATE TABLE registro_importado (ciclo_id INTEGER PRIMARY KEY, exportado TEXT NOT NULL)");
        }
    }

    private static int contar(Database db, String sql) throws Exception {
        try (Statement st = db.conexion().createStatement(); ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getInt(1);
        }
    }

    @Test
    void migraConservandoSalidasHechas(@TempDir Path dir) throws Exception {
        Path archivo = dir.resolve("running.db");
        baseVieja(archivo);
        byte[] antes = Files.readAllBytes(archivo);
        try (Database db = Database.abrir(archivo)) {
            assertEquals(0, contar(db, "SELECT COUNT(*) FROM ciclo"));
            assertEquals(0, contar(db, "SELECT COUNT(*) FROM semana"));
            assertEquals(0, contar(db, "SELECT COUNT(*) FROM anotacion_sesion"));
            assertEquals(0, contar(db, "SELECT COUNT(*) FROM plantilla"));
            assertEquals(3, contar(db, "SELECT COUNT(*) FROM salida_hecha WHERE ciclo_id IS NULL AND id_plan IS NULL"));
            assertEquals(2, contar(db, "SELECT COUNT(*) FROM marca"));
            assertEquals(2, contar(db, "PRAGMA user_version"));
            Corredor corredor = new CorredorRepo(db, 1).cargar();
            assertEquals(172, corredor.fcu());
            assertNull(corredor.ritmos());
            assertEquals(PerfilVelocidad.SPEEDSTER, corredor.perfil());
        }
        Path copia = dir.resolve("running.db.antes-ritmo");
        assertTrue(Files.exists(copia));
        assertTrue(java.util.Arrays.equals(antes, Files.readAllBytes(copia)));
    }

    @Test
    void migrarDosVecesNoHaceNada(@TempDir Path dir) throws Exception {
        Path archivo = dir.resolve("running.db");
        baseVieja(archivo);
        Database.abrir(archivo).close();
        Files.delete(dir.resolve("running.db.antes-ritmo"));
        Database.abrir(archivo).close();
        assertFalse(Files.exists(dir.resolve("running.db.antes-ritmo")));
    }

    @Test
    void copiaExistenteNoSePisa(@TempDir Path dir) throws Exception {
        Path archivo = dir.resolve("running.db");
        baseVieja(archivo);
        Files.writeString(dir.resolve("running.db.antes-ritmo"), "otra copia");
        Database.abrir(archivo).close();
        assertEquals("otra copia", Files.readString(dir.resolve("running.db.antes-ritmo")));
        assertTrue(Files.exists(dir.resolve("running.db.antes-ritmo-1")));
    }

    @Test
    void baseNuevaNoCreaCopia(@TempDir Path dir) throws Exception {
        Database.abrir(dir.resolve("running.db")).close();
        assertFalse(Files.exists(dir.resolve("running.db.antes-ritmo")));
    }

    @Test
    void noReutilizaIdsDeCicloViejos(@TempDir Path dir) throws Exception {
        Path archivo = dir.resolve("running.db");
        baseVieja(archivo);
        try (Database db = Database.abrir(archivo)) {
            assertEquals(2, new CicloRepo(db, 1).siguienteId());
        }
    }
}
