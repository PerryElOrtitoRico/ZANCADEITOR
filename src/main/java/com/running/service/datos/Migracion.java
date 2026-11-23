package com.running.service.datos;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Pasa una base del motor viejo (zonas de FC, ciclo automático) al motor por ritmo. Antes de tocar nada copia el
 * archivo a {@code running.db.antes-ritmo} (sin pisar una copia anterior). Borra los ciclos y lo que cuelga de ellos y
 * las plantillas editadas; conserva las salidas hechas (sin ciclo), las marcas y la FCU.
 */
final class Migracion {

    static final int VERSION = 2;

    private Migracion() {}

    /**
     * Migra si hace falta. Devuelve el último id de ciclo usado por la base vieja (0 si no migró), para que los ciclos
     * nuevos no reutilicen ids: el celular guarda lo hecho por id de ciclo.
     */
    static long aVersion2(Path archivo, Connection c) throws SQLException {
        try (Statement st = c.createStatement()) {
            int version;
            try (ResultSet rs = st.executeQuery("PRAGMA user_version")) {
                version = rs.next() ? rs.getInt(1) : 0;
            }
            if (version >= VERSION || !existeTabla(st, "ciclo")) return 0;
            long ultimoId;
            try (ResultSet rs = st.executeQuery("SELECT MAX(COALESCE((SELECT MAX(id) FROM ciclo), 0),"
                    + " COALESCE((SELECT seq FROM sqlite_sequence WHERE name = 'ciclo'), 0))")) {
                ultimoId = rs.next() ? rs.getLong(1) : 0;
            }
            copiar(archivo);
            boolean auto = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                for (String tabla : new String[]{"bloque", "salida_plan", "semana", "ciclo"}) {
                    st.execute("DROP TABLE IF EXISTS " + tabla);
                }
                for (String tabla : new String[]{"anotacion_sesion", "registro_importado", "plantilla"}) {
                    if (existeTabla(st, tabla)) st.execute("DELETE FROM " + tabla);
                }
                if (existeTabla(st, "salida_hecha")) st.execute("UPDATE salida_hecha SET ciclo_id = NULL, id_plan = NULL");
                if (existeTabla(st, "perfil")) {
                    if (!existeColumna(st, "perfil", "perfil")) {
                        st.execute("ALTER TABLE perfil ADD COLUMN perfil TEXT NOT NULL DEFAULT 'SPEEDSTER'");
                    }
                    st.execute("UPDATE perfil SET ritmos_json = 'null'");
                }
                c.commit();
                return ultimoId;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(auto);
            }
        }
    }

    private static void copiar(Path archivo) throws SQLException {
        Path destino = archivo.resolveSibling(archivo.getFileName() + ".antes-ritmo");
        for (int i = 1; Files.exists(destino); i++) {
            destino = archivo.resolveSibling(archivo.getFileName() + ".antes-ritmo-" + i);
        }
        try {
            Files.copy(archivo, destino);
        } catch (IOException e) {
            throw new SQLException("No se pudo copiar la base antes de migrarla a " + destino + ": " + e.getMessage(), e);
        }
    }

    private static boolean existeTabla(Statement st, String tabla) throws SQLException {
        try (ResultSet rs = st.executeQuery("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = '" + tabla + "'")) {
            return rs.next();
        }
    }

    private static boolean existeColumna(Statement st, String tabla, String columna) throws SQLException {
        try (ResultSet rs = st.executeQuery("PRAGMA table_info(" + tabla + ")")) {
            while (rs.next()) if (columna.equals(rs.getString("name"))) return true;
        }
        return false;
    }
}
