package com.running.service.datos;

import com.running.model.Usuario;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** Los perfiles (tabla {@code usuario}). El primero es el de id más bajo. */
public final class UsuarioRepo {

    private final Database db;

    public UsuarioRepo(Database db) {
        this.db = db;
    }

    /** Ordenados por id. */
    public List<Usuario> listar() throws SQLException {
        List<Usuario> lista = new ArrayList<>();
        try (Statement st = db.conexion().createStatement();
                ResultSet rs = st.executeQuery("SELECT id, nombre FROM usuario ORDER BY id")) {
            while (rs.next()) lista.add(new Usuario(rs.getLong(1), rs.getString(2)));
        }
        return List.copyOf(lista);
    }

    public Usuario crear(String nombre) throws SQLException {
        String limpio = validar(nombre);
        try (PreparedStatement ps = db.conexion().prepareStatement("INSERT INTO usuario (nombre) VALUES (?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, limpio);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                return new Usuario(rs.getLong(1), limpio);
            }
        }
    }

    public void renombrar(long id, String nombre) throws SQLException {
        String limpio = validar(nombre);
        try (PreparedStatement ps = db.conexion().prepareStatement("UPDATE usuario SET nombre = ? WHERE id = ?")) {
            ps.setString(1, limpio);
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    public boolean esPrimero(long id) throws SQLException {
        try (Statement st = db.conexion().createStatement();
                ResultSet rs = st.executeQuery("SELECT MIN(id) FROM usuario")) {
            return rs.next() && rs.getLong(1) == id;
        }
    }

    private static String validar(String nombre) {
        if (nombre == null || nombre.isBlank()) throw new IllegalArgumentException("El nombre no puede estar vacío.");
        return nombre.strip();
    }
}
