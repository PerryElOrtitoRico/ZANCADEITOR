package com.running.service.datos;

import com.running.registro.RegistroArchivo;
import com.running.registro.SalidaRegistro;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Salidas hechas, importadas del celular. Cada salida queda asignada a un ciclo: el de su sesión del plan o, si es
 * extra (o su sesión ya no existe), el que cubre su fecha. Importar nunca borra y no pisa las de otros ciclos.
 */
public final class RegistroRepo {

    private final Database db;

    public RegistroRepo(Database db) {
        this.db = db;
    }

    /**
     * Lo que pasó al importar: {@code omitidas} son las de otro ciclo que no se tocaron y {@code borradas} las que
     * llegaron marcadas como borradas en el celular (se eliminaron de la base si estaban).
     */
    public record Resultado(int omitidas, int borradas) {}

    /**
     * Agrega las salidas del archivo; una con el mismo id que otra del mismo ciclo (o sin ciclo) la reemplaza. Una
     * marcada como borrada se elimina de la base.
     */
    public Resultado importar(RegistroArchivo registro) throws SQLException {
        return db.transaccion(c -> {
            int omitidas = 0;
            int borradas = 0;
            for (SalidaRegistro s : registro.salidas()) {
                if (s.estaBorrada()) {
                    borrar(c, s.id());
                    borradas++;
                    continue;
                }
                Long ciclo = cicloDe(c, s);
                Long actual = cicloGuardado(c, s.id());
                if (actual != null && ciclo != null && !actual.equals(ciclo)) {
                    omitidas++;
                    continue;
                }
                if (ciclo == null) ciclo = actual;
                guardar(c, s, ciclo);
            }
            return new Resultado(omitidas, borradas);
        });
    }

    private static void borrar(Connection c, String id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM salida_hecha WHERE id = ?")) {
            ps.setString(1, id);
            ps.executeUpdate();
        }
    }

    /** Las salidas del ciclo, por fecha: las vinculadas a su plan, y las sin ciclo cuya fecha cae en él. */
    public List<SalidaRegistro> listar(long cicloId) throws SQLException {
        List<SalidaRegistro> lista = new ArrayList<>();
        try (PreparedStatement ps = db.conexion().prepareStatement("SELECT id, id_plan, inicio, segundos, metros,"
                + " fc_media, calorias, pasos, como_termine, nota, origen, id_actividad FROM salida_hecha"
                + " WHERE ciclo_id = ? OR (ciclo_id IS NULL AND substr(inicio, 1, 10) BETWEEN"
                + " (SELECT MIN(lunes) FROM semana WHERE ciclo_id = ?)"
                + " AND (SELECT date(MAX(lunes), '+6 days') FROM semana WHERE ciclo_id = ?))"
                + " ORDER BY inicio, id")) {
            ps.setLong(1, cicloId);
            ps.setLong(2, cicloId);
            ps.setLong(3, cicloId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(new SalidaRegistro(rs.getString(1), rs.getString(2), rs.getString(3), rs.getInt(4),
                            rs.getInt(5), CicloRepo.enteroONulo(rs, 6), CicloRepo.enteroONulo(rs, 7),
                            CicloRepo.enteroONulo(rs, 8), CicloRepo.enteroONulo(rs, 9), rs.getString(10),
                            rs.getString(11), rs.getString(12)));
                }
            }
        }
        return List.copyOf(lista);
    }

    private static Long cicloDe(Connection c, SalidaRegistro s) throws SQLException {
        if (s.idPlan() != null) {
            try (PreparedStatement ps = c.prepareStatement("SELECT ciclo_id FROM salida_plan WHERE id = ?")) {
                ps.setString(1, s.idPlan());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) return rs.getLong(1);
                }
            }
        }
        // Si hay varios ciclos que cubren la fecha, el más nuevo
        try (PreparedStatement ps = c.prepareStatement("SELECT ciclo_id FROM semana GROUP BY ciclo_id"
                + " HAVING MIN(lunes) <= ? AND date(MAX(lunes), '+6 days') >= ? ORDER BY ciclo_id DESC LIMIT 1")) {
            String fecha = s.inicio().substring(0, 10);
            ps.setString(1, fecha);
            ps.setString(2, fecha);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : null;
            }
        }
    }

    /** El ciclo de la salida ya guardada; null si no existe o no tiene ciclo. */
    private static Long cicloGuardado(Connection c, String id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT ciclo_id FROM salida_hecha WHERE id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                long v = rs.getLong(1);
                return rs.wasNull() ? null : v;
            }
        }
    }

    private static void guardar(Connection c, SalidaRegistro s, Long ciclo) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("INSERT OR REPLACE INTO salida_hecha (id, ciclo_id, id_plan,"
                + " inicio, segundos, metros, fc_media, calorias, pasos, como_termine, nota, origen, id_actividad)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, s.id());
            ps.setObject(2, ciclo);
            ps.setString(3, s.idPlan());
            ps.setString(4, s.inicio());
            ps.setInt(5, s.segundos());
            ps.setInt(6, s.metros());
            ps.setObject(7, s.fcMedia());
            ps.setObject(8, s.calorias());
            ps.setObject(9, s.pasos());
            ps.setObject(10, s.comoTermine());
            ps.setString(11, s.nota());
            ps.setString(12, s.origen());
            ps.setString(13, s.idActividad());
            ps.executeUpdate();
        }
    }
}
