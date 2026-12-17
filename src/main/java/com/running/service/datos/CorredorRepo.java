package com.running.service.datos;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;
import com.running.model.Corredor;
import com.running.model.PerfilVelocidad;
import com.running.model.RitmosMcMillan;
import java.io.IOException;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;

/** Perfil del corredor: FCU (opcional), ritmos de McMillan, perfil de velocidad y marcas cargadas a mano. */
public final class CorredorRepo {

    static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(LocalDate.class, new TypeAdapter<LocalDate>() {
                @Override
                public void write(JsonWriter out, LocalDate v) throws IOException {
                    if (v == null) out.nullValue(); else out.value(v.toString());
                }

                @Override
                public LocalDate read(JsonReader in) throws IOException {
                    if (in.peek() == JsonToken.NULL) {
                        in.nextNull();
                        return null;
                    }
                    return LocalDate.parse(in.nextString());
                }
            })
            .create();

    private final Database db;

    public CorredorRepo(Database db) {
        this.db = db;
    }

    public Corredor cargar() throws SQLException {
        int fcu = 0;
        RitmosMcMillan ritmos = null;
        PerfilVelocidad perfil = PerfilVelocidad.SPEEDSTER;
        Map<Double, Integer> marcas = new TreeMap<>();
        try (Statement st = db.conexion().createStatement()) {
            try (ResultSet rs = st.executeQuery("SELECT fcu, ritmos_json, perfil FROM perfil WHERE usuario_id = 1")) {
                if (rs.next()) {
                    fcu = rs.getInt(1);
                    try {
                        ritmos = GSON.fromJson(rs.getString(2), RitmosMcMillan.class);
                    } catch (JsonParseException | java.time.DateTimeException e) {
                        throw new IllegalStateException("Los ritmos guardados en el perfil están dañados."
                                + " Volvé a cargar el PDF de McMillan.", e);
                    }
                    perfil = PerfilVelocidad.valueOf(rs.getString(3));
                }
            }
            try (ResultSet rs = st.executeQuery("SELECT km, ritmo_seg_km FROM marca")) {
                while (rs.next()) marcas.put(rs.getDouble(1), rs.getInt(2));
            }
        }
        return new Corredor(fcu, ritmos, perfil, marcas);
    }

    public void guardar(Corredor corredor) throws SQLException {
        db.transaccion(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE perfil SET fcu = ?, ritmos_json = ?, perfil = ? WHERE usuario_id = 1")) {
                ps.setInt(1, corredor.fcu());
                ps.setString(2, GSON.toJson(corredor.ritmos()));
                ps.setString(3, corredor.perfil().name());
                ps.executeUpdate();
            }
            try (Statement st = c.createStatement()) {
                st.executeUpdate("DELETE FROM marca");
            }
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO marca (usuario_id, km, ritmo_seg_km) VALUES (1, ?, ?)")) {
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
