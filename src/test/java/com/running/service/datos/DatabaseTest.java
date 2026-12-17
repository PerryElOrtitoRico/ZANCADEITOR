package com.running.service.datos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DatabaseTest {

    @Test
    void creaTablasYPerfil(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            Set<String> tablas = new HashSet<>();
            try (Statement st = db.conexion().createStatement();
                 ResultSet rs = st.executeQuery("SELECT name FROM sqlite_master WHERE type = 'table'")) {
                while (rs.next()) tablas.add(rs.getString(1));
            }
            for (String t : new String[]{"perfil", "plantilla", "ciclo", "semana", "salida_plan", "bloque",
                    "salida_hecha", "anotacion_sesion", "marca"}) {
                assertTrue(tablas.contains(t), "falta la tabla " + t);
            }
            assertEquals(1, filas(db, "perfil"));
        }
        // Abrir de nuevo no duplica la fila del perfil
        try (Database db = DatosPrueba.abrir(dir)) {
            assertEquals(1, filas(db, "perfil"));
        }
    }

    @Test
    void rutaPorDefecto_noUsaUserDir() {
        Path home = Path.of("/home/yo");
        assertEquals(Path.of("/datos/running/running.db"), Database.rutaPorDefecto("/datos", home));
        assertEquals(Path.of("/home/yo/.local/share/running/running.db"), Database.rutaPorDefecto(null, home));
        assertEquals(Path.of("/home/yo/.local/share/running/running.db"), Database.rutaPorDefecto("", home));
        // Un XDG_DATA_HOME relativo se ignora: dependería del directorio de trabajo
        assertEquals(Path.of("/home/yo/.local/share/running/running.db"), Database.rutaPorDefecto("datos", home));
        assertTrue(Database.rutaPorDefecto().isAbsolute());
    }

    @Test
    void archivoDanado_seRespalda(@TempDir Path dir) throws Exception {
        Path archivo = dir.resolve("running.db");
        byte[] basura = "esto no es una base de datos de SQLite, ".repeat(20).getBytes();
        java.nio.file.Files.write(archivo, basura);
        java.sql.SQLException e = org.junit.jupiter.api.Assertions.assertThrows(java.sql.SQLException.class,
                () -> Database.abrir(archivo));
        assertTrue(e.getMessage().contains("dañado"), e.getMessage());
        assertTrue(e.getMessage().contains("running.db.danado-"), e.getMessage());
        // El original sigue igual y hay una copia idéntica
        assertTrue(java.util.Arrays.equals(basura, java.nio.file.Files.readAllBytes(archivo)));
        try (var copias = java.nio.file.Files.list(dir)) {
            var respaldos = copias.filter(p -> p.getFileName().toString().startsWith("running.db.danado-")).toList();
            assertEquals(1, respaldos.size());
            assertTrue(java.util.Arrays.equals(basura, java.nio.file.Files.readAllBytes(respaldos.get(0))));
        }
    }

    @Test
    void plantillaDanada_mensajeClaro(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            try (Statement st = db.conexion().createStatement()) {
                st.executeUpdate("INSERT INTO plantilla (id, json) VALUES (1, '{no es json')");
                st.executeUpdate("UPDATE perfil SET ritmos_json = '[[[' WHERE usuario_id = 1");
            }
            IllegalStateException t = org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
                    () -> new TablasRepo(db).cargar());
            assertTrue(t.getMessage().contains("dañadas"), t.getMessage());
            IllegalStateException c = org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
                    () -> new CorredorRepo(db, 1).cargar());
            assertTrue(c.getMessage().contains("dañados"), c.getMessage());
            // Restaurar arregla las tablas
            assertEquals(com.running.service.calculo.Tablas.originales(), new TablasRepo(db).restaurar());
        }
    }

    private static int filas(Database db, String tabla) throws Exception {
        try (Statement st = db.conexion().createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + tabla)) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
