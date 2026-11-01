package com.running.service.datos;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import com.running.model.Corredor;
import java.lang.reflect.Type;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.TreeMap;

/** Perfil del corredor: FCU, ritmos por zona y marcas cargadas a mano. */
public final class CorredorRepo {

    private static final Gson GSON = new Gson();
    private static final Type RITMOS = new TypeToken<TreeMap<Integer, Integer>>() {}.getType();

    private final Database db;

    public CorredorRepo(Database db) {
        this.db = db;
    }

    public Corredor cargar() throws SQLException {
        int fcu = 0;
        Map<Integer, Integer> ritmos = new TreeMap<>();
        Map<Double, Integer> marcas = new TreeMap<>();
        try (Statement st = db.conexion().createStatement()) {
            try (ResultSet rs = st.executeQuery("SELECT fcu, ritmos_json FROM perfil WHERE id = 1")) {
                if (rs.next()) {
                    fcu = rs.getInt(1);
                    try {
                        Map<Integer, Integer> leidos = GSON.fromJson(rs.getString(2), RITMOS);
                        if (leidos != null) ritmos = leidos;
                    } catch (JsonParseException e) {
                        throw new IllegalStateException("Los ritmos guardados en el perfil están dañados."
                                + " Volvé a cargarlos.", e);
                    }
                }
            }
            try (ResultSet rs = st.executeQuery("SELECT km, ritmo_seg_km FROM marca")) {
                while (rs.next()) marcas.put(rs.getDouble(1), rs.getInt(2));
            }
        }
        return new Corredor(fcu, ritmos, marcas);
    }

    public void guardar(Corredor corredor) throws SQLException {
        db.transaccion(c -> {
            try (PreparedStatement ps = c.prepareStatement("UPDATE perfil SET fcu = ?, ritmos_json = ? WHERE id = 1")) {
                ps.setInt(1, corredor.fcu());
                ps.setString(2, GSON.toJson(new TreeMap<>(corredor.ritmosSegKm())));
                ps.executeUpdate();
            }
            try (Statement st = c.createStatement()) {
                st.executeUpdate("DELETE FROM marca");
            }
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO marca (km, ritmo_seg_km) VALUES (?, ?)")) {
                for (Map.Entry<Double, Integer> m : corredor.marcasManual().entrySet()) {
                    ps.setDouble(1, m.getKey());
                    ps.setInt(2, m.getValue());
                    ps.executeUpdate();
                }
            }
            return null;
        });
    }
}
