package com.running.service.datos;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.running.service.calculo.Tablas;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Tablas del método editadas por el usuario, guardadas como un solo JSON. Sin ediciones valen las originales.
 * Validar que los valores estén en rango es tarea de quien edita, no de este repositorio.
 */
public final class TablasRepo {

    private static final Gson GSON = new Gson();

    private final Database db;

    public TablasRepo(Database db) {
        this.db = db;
    }

    public Tablas cargar() throws SQLException {
        try (Statement st = db.conexion().createStatement();
             ResultSet rs = st.executeQuery("SELECT json FROM plantilla WHERE id = 1")) {
            if (!rs.next()) return Tablas.originales();
            try {
                Tablas t = GSON.fromJson(rs.getString(1), Tablas.class);
                if (t != null) return Tablas.completar(t);
            } catch (JsonParseException e) {
                // cae al mensaje de abajo
            }
            throw new IllegalStateException("Las tablas guardadas están dañadas. Restaurá los valores originales"
                    + " desde Plantillas.");
        }
    }

    public void guardar(Tablas tablas) throws SQLException {
        db.transaccion(c -> {
            try (PreparedStatement ps = c.prepareStatement("INSERT OR REPLACE INTO plantilla (id, json) VALUES (1, ?)")) {
                ps.setString(1, GSON.toJson(tablas));
                ps.executeUpdate();
            }
            return null;
        });
    }

    /** Descarta las ediciones y devuelve las tablas originales. */
    public Tablas restaurar() throws SQLException {
        db.transaccion(c -> {
            try (Statement st = c.createStatement()) {
                st.executeUpdate("DELETE FROM plantilla");
            }
            return null;
        });
        return Tablas.originales();
    }
}
