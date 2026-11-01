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
                    "salida_hecha", "marca"}) {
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
        Path ruta = Database.rutaPorDefecto();
        assertTrue(ruta.isAbsolute());
        assertTrue(ruta.endsWith(Path.of("running", "running.db")));
        assertTrue(!ruta.startsWith(Path.of(System.getProperty("user.dir"))));
    }

    private static int filas(Database db, String tabla) throws Exception {
        try (Statement st = db.conexion().createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + tabla)) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
