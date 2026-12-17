package com.running.service.datos;

import com.running.registro.AnotacionSesion;
import com.running.registro.JsonRunning;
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
 * extra (o su sesión ya no existe), el que cubre su fecha. Importar solo borra las que llegan marcadas como borradas y no pisa las de otros ciclos.
 * Todo es del perfil del repo: no ve, ni guarda en, ni pisa nada de otro perfil.
 */
public final class RegistroRepo {

    private final Database db;
    private final long usuario;

    public RegistroRepo(Database db, long usuario) {
        this.db = db;
        this.usuario = usuario;
    }

    /**
     * Lo que pasó al importar: {@code omitidas} son las de otro ciclo que no se tocaron, {@code borradas} las que
     * llegaron marcadas como borradas en el celular (se eliminaron de la base si estaban), {@code sinCiclo} las
     * guardadas sin ningún ciclo que las cubra, {@code porCiclo} cuántas se guardaron en cada ciclo y
     * {@code deOtroPerfil} las que ya están en otro perfil o son de una sesión de otro perfil (no se tocaron).
     */
    public record Resultado(int omitidas, int borradas, int sinCiclo, java.util.SortedMap<Long, Integer> porCiclo,
                            int deOtroPerfil) {}

    /**
     * Agrega las salidas del archivo. Una vinculada a una sesión va al ciclo de esa sesión; una extra (o con una
     * sesión que ya no existe) conserva el ciclo con que ya estaba guardada y, si es nueva, va al ciclo que cubre su
     * fecha. Una con el mismo id que otra del mismo ciclo (o sin ciclo) la reemplaza; si su sesión es de otro ciclo
     * que el guardado, se omite. Una marcada como borrada se elimina de la base. Una que ya está en otro perfil, o
     * de una sesión de otro perfil, no se toca.
     *
     * @throws RegistroDeOtroPerfilException si el registro es de un ciclo de otro perfil; no se importa nada
     */
    public Resultado importar(RegistroArchivo registro) throws SQLException {
        String dueño = perfilAjenoDelCiclo(registro.cicloId());
        if (dueño != null) throw new RegistroDeOtroPerfilException(dueño);
        return db.transaccion(c -> {
            int omitidas = 0;
            int borradas = 0;
            int sinCiclo = 0;
            int deOtroPerfil = 0;
            java.util.SortedMap<Long, Integer> porCiclo = new java.util.TreeMap<>();
            for (SalidaRegistro s : registro.salidas()) {
                if (esDeOtroPerfil(c, s)) {
                    deOtroPerfil++;
                    continue;
                }
                if (s.estaBorrada()) {
                    borrar(c, s.id());
                    borradas++;
                    continue;
                }
                Long delPlan = cicloDeLaSesion(c, s);
                Long actual = cicloGuardado(c, s.id());
                Long ciclo;
                if (delPlan != null) {
                    if (actual != null && !actual.equals(delPlan)) {
                        omitidas++;
                        continue;
                    }
                    ciclo = delPlan;
                } else {
                    // Por fecha no se discute: si ya tenía ciclo se lo conserva y se actualiza
                    ciclo = actual != null ? actual : cicloDeLaFecha(c, s);
                }
                guardar(c, s, ciclo);
                if (ciclo == null) sinCiclo++;
                else porCiclo.merge(ciclo, 1, Integer::sum);
            }
            for (AnotacionSesion a : registro.anotaciones()) {
                guardarAnotacion(c, a);
            }
            if (registro.cicloId() != null && registro.exportado() != null) {
                try (PreparedStatement ps = c.prepareStatement("INSERT INTO registro_importado (ciclo_id, exportado)"
                        + " VALUES (?, ?) ON CONFLICT (ciclo_id) DO UPDATE SET exportado = max(exportado, excluded.exportado)")) {
                    ps.setLong(1, registro.cicloId());
                    ps.setString(2, registro.exportado());
                    ps.executeUpdate();
                }
            }
            return new Resultado(omitidas, borradas, sinCiclo, porCiclo, deOtroPerfil);
        });
    }

    /** El nombre del perfil dueño del ciclo si es de otro; null si es de este, no existe o no hay ciclo. */
    private String perfilAjenoDelCiclo(Long cicloId) throws SQLException {
        if (cicloId == null) return null;
        try (PreparedStatement ps = db.conexion().prepareStatement("SELECT u.nombre FROM ciclo c"
                + " JOIN usuario u ON u.id = c.usuario_id WHERE c.id = ? AND c.usuario_id <> ?")) {
            ps.setLong(1, cicloId);
            ps.setLong(2, usuario);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    /** true si la salida ya está guardada en otro perfil o su sesión es de un ciclo de otro perfil. */
    private boolean esDeOtroPerfil(Connection c, SalidaRegistro s) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM salida_hecha WHERE id = ? AND usuario_id <> ?"
                + " UNION ALL SELECT 1 FROM salida_plan p JOIN ciclo k ON k.id = p.ciclo_id"
                + " WHERE p.id = ? AND k.usuario_id <> ?")) {
            ps.setString(1, s.id());
            ps.setLong(2, usuario);
            ps.setString(3, s.idPlan());
            ps.setLong(4, usuario);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /**
     * true si el registro trae fecha de exportación y es anterior a la del más nuevo ya importado de su ciclo:
     * importarlo volvería atrás correcciones y reviviría salidas borradas después.
     */
    public boolean esMasViejoQueElImportado(RegistroArchivo registro) throws SQLException {
        Integer c = compararConElImportado(registro);
        return c != null && c < 0;
    }

    /** true si ya se importó exactamente este registro (misma fecha de exportación en su ciclo). */
    public boolean yaImportado(RegistroArchivo registro) throws SQLException {
        Integer c = compararConElImportado(registro);
        return c != null && c == 0;
    }

    /** La fecha de exportación del registro contra la del más nuevo importado de su ciclo; null si no se puede comparar. */
    private Integer compararConElImportado(RegistroArchivo registro) throws SQLException {
        if (registro.cicloId() == null || registro.exportado() == null) return null;
        try (PreparedStatement ps = db.conexion().prepareStatement(
                // Un ciclo de otro perfil no cuenta: así importar llega a avisar de quién es
                "SELECT exportado FROM registro_importado WHERE ciclo_id = ?"
                        + " AND ciclo_id NOT IN (SELECT id FROM ciclo WHERE usuario_id <> ?)")) {
            ps.setLong(1, registro.cicloId());
            ps.setLong(2, usuario);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? registro.exportado().compareTo(rs.getString(1)) : null;
            }
        }
    }

    /** Las anotaciones de las sesiones del ciclo (cómo llegué, cómo terminé, nota). */
    public List<AnotacionSesion> listarAnotaciones(long cicloId) throws SQLException {
        List<AnotacionSesion> lista = new ArrayList<>();
        try (PreparedStatement ps = db.conexion().prepareStatement("SELECT id_plan, como_llegue, como_termine, nota"
                + " FROM anotacion_sesion WHERE ciclo_id = ? AND usuario_id = ? ORDER BY id_plan")) {
            ps.setLong(1, cicloId);
            ps.setLong(2, usuario);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(new AnotacionSesion(rs.getString(1), CicloRepo.enteroONulo(rs, 2),
                            CicloRepo.enteroONulo(rs, 3), rs.getString(4)));
                }
            }
        }
        return List.copyOf(lista);
    }

    /**
     * Guarda (o reemplaza) la anotación; su ciclo es el de la sesión, null si la sesión ya no existe. Si la sesión o
     * la anotación ya guardada son de otro perfil, no se toca.
     */
    private void guardarAnotacion(Connection c, AnotacionSesion a) throws SQLException {
        Long ciclo = null;
        try (PreparedStatement ps = c.prepareStatement("SELECT p.ciclo_id, k.usuario_id FROM salida_plan p"
                + " JOIN ciclo k ON k.id = p.ciclo_id WHERE p.id = ?")) {
            ps.setString(1, a.idPlan());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    if (rs.getLong(2) != usuario) return;
                    ciclo = rs.getLong(1);
                }
            }
        }
        try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM anotacion_sesion WHERE id_plan = ? AND usuario_id <> ?")) {
            ps.setString(1, a.idPlan());
            ps.setLong(2, usuario);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return;
            }
        }
        try (PreparedStatement ps = c.prepareStatement("INSERT OR REPLACE INTO anotacion_sesion (id_plan, ciclo_id,"
                + " como_llegue, como_termine, nota, usuario_id) VALUES (?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, a.idPlan());
            ps.setObject(2, ciclo);
            ps.setObject(3, a.comoLlegue());
            ps.setObject(4, a.comoTermine());
            ps.setString(5, a.nota());
            ps.setLong(6, usuario);
            ps.executeUpdate();
        }
    }

    private void borrar(Connection c, String id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM salida_hecha WHERE id = ? AND usuario_id = ?")) {
            ps.setString(1, id);
            ps.setLong(2, usuario);
            ps.executeUpdate();
        }
    }

    private static final String COLUMNAS = "SELECT id, id_plan, inicio, segundos, metros, fc_media, calorias, pasos,"
            + " como_termine, nota, origen, id_actividad, detalle, zapatilla_id FROM salida_hecha";

    /** Las salidas del ciclo, por fecha: las vinculadas a su plan, y las sin ciclo cuya fecha cae en él. */
    public List<SalidaRegistro> listar(long cicloId) throws SQLException {
        try (PreparedStatement ps = db.conexion().prepareStatement(COLUMNAS
                + " WHERE usuario_id = ? AND (ciclo_id = ? OR (ciclo_id IS NULL AND substr(inicio, 1, 10) BETWEEN"
                + " (SELECT MIN(lunes) FROM semana WHERE ciclo_id = ?)"
                + " AND (SELECT date(MAX(lunes), '+6 days') FROM semana WHERE ciclo_id = ?)))"
                + " ORDER BY inicio, id")) {
            ps.setLong(1, usuario);
            ps.setLong(2, cicloId);
            ps.setLong(3, cicloId);
            ps.setLong(4, cicloId);
            return leer(ps);
        }
    }

    /** Todas las salidas con fecha en [desde, hastaExclusivo), tengan ciclo o no (para la historia previa a un ciclo). */
    public List<SalidaRegistro> listarEntre(java.time.LocalDate desde, java.time.LocalDate hastaExclusivo)
            throws SQLException {
        try (PreparedStatement ps = db.conexion().prepareStatement(COLUMNAS
                + " WHERE usuario_id = ? AND substr(inicio, 1, 10) >= ? AND substr(inicio, 1, 10) < ? ORDER BY inicio, id")) {
            ps.setLong(1, usuario);
            ps.setString(2, desde.toString());
            ps.setString(3, hastaExclusivo.toString());
            return leer(ps);
        }
    }

    private static List<SalidaRegistro> leer(PreparedStatement ps) throws SQLException {
        List<SalidaRegistro> lista = new ArrayList<>();
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                lista.add(new SalidaRegistro(rs.getString(1), rs.getString(2), rs.getString(3), rs.getInt(4),
                        rs.getInt(5), CicloRepo.enteroONulo(rs, 6), CicloRepo.enteroONulo(rs, 7),
                        CicloRepo.enteroONulo(rs, 8), CicloRepo.enteroONulo(rs, 9), rs.getString(10),
                        rs.getString(11), rs.getString(12), null, JsonRunning.detalleDeJson(rs.getString(13)), rs.getString(14)));
            }
        }
        return List.copyOf(lista);
    }

    /** El ciclo de la sesión a la que está vinculada la salida; null si es extra o la sesión ya no existe. */
    private static Long cicloDeLaSesion(Connection c, SalidaRegistro s) throws SQLException {
        if (s.idPlan() == null) return null;
        try (PreparedStatement ps = c.prepareStatement("SELECT ciclo_id FROM salida_plan WHERE id = ?")) {
            ps.setString(1, s.idPlan());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : null;
            }
        }
    }

    /** El ciclo del perfil que cubre la fecha de la salida (el más nuevo si hay varios); null si ninguno. */
    private Long cicloDeLaFecha(Connection c, SalidaRegistro s) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT ciclo_id FROM semana"
                + " WHERE ciclo_id IN (SELECT id FROM ciclo WHERE usuario_id = ?) GROUP BY ciclo_id"
                + " HAVING MIN(lunes) <= ? AND date(MAX(lunes), '+6 days') >= ? ORDER BY ciclo_id DESC LIMIT 1")) {
            String fecha = s.inicio().substring(0, 10);
            ps.setLong(1, usuario);
            ps.setString(2, fecha);
            ps.setString(3, fecha);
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

    private void guardar(Connection c, SalidaRegistro s, Long ciclo) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("INSERT OR REPLACE INTO salida_hecha (id, ciclo_id, id_plan,"
                + " inicio, segundos, metros, fc_media, calorias, pasos, como_termine, nota, origen, id_actividad, detalle,"
                + " zapatilla_id, usuario_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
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
            ps.setString(14, JsonRunning.detalleAJson(s.detalle()));
            ps.setString(15, s.idZapatilla());
            ps.setLong(16, usuario);
            ps.executeUpdate();
        }
    }
}
