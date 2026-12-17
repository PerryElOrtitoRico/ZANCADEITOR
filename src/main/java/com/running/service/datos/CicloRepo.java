package com.running.service.datos;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.running.model.Bloque;
import com.running.model.BloquePrograma;
import com.running.model.RangoRitmo;
import com.running.service.calculo.RolDia;
import com.running.model.Distancia;
import com.running.model.Fase;
import com.running.model.Parametros;
import com.running.model.PlanGenerado;
import com.running.model.Salida;
import com.running.model.SemanaPlan;
import com.running.model.SesionGenerada;
import com.running.model.TipoSalida;
import com.running.model.TipoSemana;
import com.running.service.calculo.DiaPlan;
import com.running.service.calculo.Semana;
import java.lang.reflect.Type;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ciclos de entrenamiento: el plan generado con sus semanas, salidas y bloques. Guardar un ciclo que ya existe
 * reemplaza sus semanas, salidas y bloques; lo hecho ({@code salida_hecha}) nunca se toca.
 */
public final class CicloRepo {

    /** Un ciclo en la lista: lo justo para elegirlo. */
    public record Resumen(long id, Distancia distancia, LocalDate inicio, int semanas) {}

    private static final Gson GSON = new Gson();
    private static final Type LISTA_TEXTOS = new TypeToken<List<String>>() {}.getType();
    private static final Type LISTA_BLOQUES = new TypeToken<List<BloquePrograma>>() {}.getType();
    /** El id de cada salida del plan empieza con {@code c<cicloId>-}. */
    private static final Pattern ID_SALIDA = Pattern.compile("^c(\\d+)-");

    private final Database db;
    private final long usuario;

    /** Solo ve y toca los ciclos de ese perfil. */
    public CicloRepo(Database db, long usuario) {
        this.db = db;
        this.usuario = usuario;
    }

    /** Frena si el ciclo existe y es de otro perfil (los ids de ciclo son únicos en toda la base). */
    private void exigirPropio(Connection c, long cicloId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM ciclo WHERE id = ? AND usuario_id <> ?")) {
            ps.setLong(1, cicloId);
            ps.setLong(2, usuario);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) throw new IllegalArgumentException("El ciclo " + cicloId + " es de otro perfil.");
            }
        }
    }

    /** Un id que ningún ciclo usa ni usó (los borrados no se reutilizan); sirve para generar un plan nuevo antes de guardarlo. */
    public long siguienteId() throws SQLException {
        try (Statement st = db.conexion().createStatement();
             ResultSet rs = st.executeQuery("SELECT MAX(COALESCE((SELECT MAX(id) FROM ciclo), 0),"
                     + " COALESCE((SELECT seq FROM sqlite_sequence WHERE name = 'ciclo'), 0)) + 1")) {
            rs.next();
            return rs.getLong(1);
        }
    }

    /**
     * Guarda el plan. El ciclo es el que dicen los ids de sus salidas ({@code c<id>-…}); si ya existía, se
     * reemplaza. Devuelve el id del ciclo.
     */
    public long guardar(PlanGenerado plan) throws SQLException {
        long id = cicloDe(plan);
        db.transaccion(c -> {
            exigirPropio(c, id);
            borrarCiclo(c, id);
            Parametros p = plan.parametros();
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO ciclo (id, distancia, carrera, nivel, dias, inicio,"
                    + " bloques_json, avisos_json, usuario_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                ps.setLong(1, id);
                ps.setString(2, p.distancia().name());
                ps.setString(3, p.fin().toString()); // columna vieja «carrera»: guarda el fin del plan
                ps.setInt(4, p.nivel());
                ps.setInt(5, p.dias());
                ps.setString(6, p.inicio().toString());
                ps.setString(7, GSON.toJson(p.bloques()));
                ps.setString(8, GSON.toJson(plan.avisos()));
                ps.setLong(9, usuario);
                ps.executeUpdate();
            }
            for (SemanaPlan s : plan.semanas()) {
                insertarSemana(c, id, s);
                int orden = 0;
                for (SesionGenerada sesion : s.sesiones()) {
                    insertarSalida(c, id, s.semana().numero(), orden++, sesion);
                }
            }
            return null;
        });
        return id;
    }

    /**
     * Reemplaza una salida del ciclo (la que tiene el mismo id) y recalcula la planilla y el balance de su semana.
     *
     * @throws IllegalArgumentException si el ciclo no tiene una salida con ese id
     */
    public void guardarEdicion(long cicloId, SesionGenerada sesion) throws SQLException {
        db.transaccion(c -> {
            exigirPropio(c, cicloId);
            editar(c, cicloId, sesion);
            return null;
        });
    }

    /** true si para esa semana del ciclo ya se aplicó o se dejó igual un ajuste de volumen. */
    public boolean ajusteDecidido(long cicloId, int semana) throws SQLException {
        return db.transaccion(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM ajuste_semana WHERE ciclo_id = ? AND semana = ?"
                    + " AND ciclo_id IN (SELECT id FROM ciclo WHERE usuario_id = ?)")) {
                ps.setLong(1, cicloId);
                ps.setInt(2, semana);
                ps.setLong(3, usuario);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            }
        });
    }

    /**
     * Deja decidido el ajuste de esa semana y, si se aplica, guarda los cambios (como {@link #guardarEdicion}), todo
     * junto.
     */
    public void guardarAjuste(long cicloId, int semana, boolean aplicado, List<SesionGenerada> cambios)
            throws SQLException {
        db.transaccion(c -> {
            exigirPropio(c, cicloId);
            if (aplicado) {
                for (SesionGenerada s : cambios) editar(c, cicloId, s);
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT OR REPLACE INTO ajuste_semana (ciclo_id, semana, aplicado) VALUES (?, ?, ?)")) {
                ps.setLong(1, cicloId);
                ps.setInt(2, semana);
                ps.setInt(3, aplicado ? 1 : 0);
                ps.executeUpdate();
            }
            return null;
        });
    }

    private static void editar(Connection c, long cicloId, SesionGenerada sesion) throws SQLException {
        int semana;
        int orden;
        try (PreparedStatement ps = c.prepareStatement("SELECT semana, orden FROM salida_plan WHERE id = ? AND ciclo_id = ?")) {
            ps.setString(1, sesion.id());
            ps.setLong(2, cicloId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalArgumentException("El ciclo " + cicloId + " no tiene la salida " + sesion.id());
                }
                semana = rs.getInt(1);
                orden = rs.getInt(2);
            }
        }
        borrarSalida(c, sesion.id());
        insertarSalida(c, cicloId, semana, orden, sesion);
        try (PreparedStatement ps = c.prepareStatement("UPDATE semana SET planilla_km = ?, balance_baja = ?"
                + " WHERE ciclo_id = ? AND numero = ?")) {
            double km;
            double minutos;
            double baja;
            try (PreparedStatement suma = c.prepareStatement("SELECT COALESCE(SUM(km), 0), COALESCE(SUM(minutos), 0),"
                    + " COALESCE(SUM(minutos_baja), 0) FROM salida_plan WHERE ciclo_id = ? AND semana = ?"
                    + " AND rol <> 'CARRERA'")) {
                suma.setLong(1, cicloId);
                suma.setInt(2, semana);
                try (ResultSet rs = suma.executeQuery()) {
                    rs.next();
                    km = rs.getDouble(1);
                    minutos = rs.getDouble(2);
                    baja = rs.getDouble(3);
                }
            }
            ps.setDouble(1, km);
            ps.setDouble(2, minutos > 0 ? baja / minutos : 0);
            ps.setLong(3, cicloId);
            ps.setInt(4, semana);
            ps.executeUpdate();
        }
    }

    public Optional<PlanGenerado> cargar(long cicloId) throws SQLException {
        Connection c = db.conexion();
        Parametros parametros;
        List<String> avisos;
        try (PreparedStatement ps = c.prepareStatement("SELECT distancia, carrera, nivel, dias, inicio, bloques_json,"
                + " avisos_json FROM ciclo WHERE id = ? AND usuario_id = ?")) {
            ps.setLong(1, cicloId);
            ps.setLong(2, usuario);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                List<BloquePrograma> bloques = GSON.fromJson(rs.getString(6), LISTA_BLOQUES);
                parametros = new Parametros(Distancia.valueOf(rs.getString(1)), rs.getInt(3), rs.getInt(4), LocalDate.parse(rs.getString(5)), List.copyOf(bloques));
                avisos = GSON.fromJson(rs.getString(7), LISTA_TEXTOS);
                if (avisos == null) avisos = List.of();
            }
        }
        List<SemanaPlan> semanas = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT numero, lunes, fase, semana_carrera, teoria_km,"
                + " planilla_km, balance_baja, tipo FROM semana WHERE ciclo_id = ? ORDER BY numero")) {
            ps.setLong(1, cicloId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int numero = rs.getInt(1);
                    Semana semana = new Semana(numero, LocalDate.parse(rs.getString(2)), Fase.valueOf(rs.getString(3)));
                    semanas.add(new SemanaPlan(semana, rs.getDouble(5), rs.getDouble(6), rs.getDouble(7),
                            sesiones(c, cicloId, numero), TipoSemana.valueOf(rs.getString(8))));
                }
            }
        }
        return Optional.of(new PlanGenerado(parametros, List.copyOf(semanas), List.copyOf(avisos)));
    }

    public List<Resumen> listar() throws SQLException {
        List<Resumen> lista = new ArrayList<>();
        try (PreparedStatement ps = db.conexion().prepareStatement("SELECT c.id, c.distancia, c.inicio,"
                + " (SELECT COUNT(*) FROM semana s WHERE s.ciclo_id = c.id) FROM ciclo c WHERE c.usuario_id = ? ORDER BY c.id")) {
            ps.setLong(1, usuario);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                lista.add(new Resumen(rs.getLong(1), Distancia.valueOf(rs.getString(2)),
                        LocalDate.parse(rs.getString(3)), rs.getInt(4)));
            }
        }
        return List.copyOf(lista);
    }

    /** Borra el ciclo y su plan. Lo hecho se conserva. */
    public void borrar(long cicloId) throws SQLException {
        db.transaccion(c -> {
            exigirPropio(c, cicloId);
            borrarCiclo(c, cicloId);
            // Lo hecho se conserva, pero ya no pertenece a ningún ciclo
            try (PreparedStatement ps = c.prepareStatement("UPDATE salida_hecha SET ciclo_id = NULL WHERE ciclo_id = ?")) {
                ps.setLong(1, cicloId);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement("UPDATE anotacion_sesion SET ciclo_id = NULL WHERE ciclo_id = ?")) {
                ps.setLong(1, cicloId);
                ps.executeUpdate();
            }
            return null;
        });
    }

    private static long cicloDe(PlanGenerado plan) {
        Long id = null;
        for (SemanaPlan s : plan.semanas()) {
            for (SesionGenerada sesion : s.sesiones()) {
                Matcher m = ID_SALIDA.matcher(sesion.id());
                if (!m.find()) {
                    throw new IllegalArgumentException("El id de la salida no tiene la forma c<ciclo>-…: " + sesion.id());
                }
                long este = Long.parseLong(m.group(1));
                if (id != null && id != este) {
                    throw new IllegalArgumentException("Las salidas del plan son de ciclos distintos: " + id + " y " + este);
                }
                id = este;
            }
        }
        if (id == null) throw new IllegalArgumentException("El plan no tiene salidas, no se sabe de qué ciclo es.");
        return id;
    }

    private static void borrarCiclo(Connection c, long id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM bloque WHERE salida_id IN"
                + " (SELECT id FROM salida_plan WHERE ciclo_id = ?)")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
        for (String tabla : new String[]{"salida_plan", "semana", "ajuste_semana"}) {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM " + tabla + " WHERE ciclo_id = ?")) {
                ps.setLong(1, id);
                ps.executeUpdate();
            }
        }
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM ciclo WHERE id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
    }

    private static void borrarSalida(Connection c, String id) throws SQLException {
        for (String tabla : new String[]{"bloque", "salida_plan"}) {
            String columna = tabla.equals("bloque") ? "salida_id" : "id";
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM " + tabla + " WHERE " + columna + " = ?")) {
                ps.setString(1, id);
                ps.executeUpdate();
            }
        }
    }

    private static void insertarSemana(Connection c, long id, SemanaPlan s) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO semana (ciclo_id, numero, lunes, fase, semana_carrera,"
                + " teoria_km, planilla_km, balance_baja, tipo) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            ps.setLong(1, id);
            ps.setInt(2, s.semana().numero());
            ps.setString(3, s.semana().lunes().toString());
            ps.setString(4, s.semana().fase().name());
            ps.setInt(5, 0); // columna vieja semana_carrera
            ps.setDouble(6, s.teoriaKm());
            ps.setDouble(7, s.planillaKm());
            ps.setDouble(8, s.balanceBaja());
            ps.setString(9, s.tipo().name());
            ps.executeUpdate();
        }
    }

    private static void insertarSalida(Connection c, long ciclo, int semana, int orden, SesionGenerada s)
            throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO salida_plan (id, ciclo_id, semana, orden, dia, rol,"
                + " fecha, tipo, nivel, minutos, km, minutos_baja) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, s.id());
            ps.setLong(2, ciclo);
            ps.setInt(3, semana);
            ps.setInt(4, orden);
            ps.setInt(5, s.dia().numero());
            ps.setString(6, s.dia().rol().name());
            ps.setString(7, s.dia().fecha() == null ? null : s.dia().fecha().toString());
            ps.setString(8, s.salida().tipo().name());
            ps.setInt(9, s.salida().nivel());
            ps.setDouble(10, s.salida().minutos());
            ps.setDouble(11, s.salida().km());
            ps.setDouble(12, s.salida().minutosBaja());
            ps.executeUpdate();
        }
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO bloque (salida_id, orden, zona, minutos, km,"
                + " repeticiones, zona_pausa, minutos_pausa, ritmo_min, ritmo_max, pausa_ritmo_min, pausa_ritmo_max)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            for (int i = 0; i < s.salida().bloques().size(); i++) {
                Bloque b = s.salida().bloques().get(i);
                RangoRitmo r = s.salida().ritmos().get(i);
                RangoRitmo pausa = s.salida().ritmosPausa().get(i);
                ps.setString(1, s.id());
                ps.setInt(2, i);
                ps.setInt(3, b.zona());
                ps.setObject(4, b.minutos());
                ps.setObject(5, b.km());
                ps.setInt(6, b.repeticiones());
                ps.setObject(7, b.zonaPausa());
                ps.setObject(8, b.minutosPausa());
                ps.setInt(9, r.minSegKm());
                ps.setInt(10, r.maxSegKm());
                ps.setObject(11, pausa == null ? null : pausa.minSegKm());
                ps.setObject(12, pausa == null ? null : pausa.maxSegKm());
                ps.executeUpdate();
            }
        }
    }

    private static List<SesionGenerada> sesiones(Connection c, long ciclo, int semana) throws SQLException {
        List<SesionGenerada> lista = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT id, dia, rol, fecha, tipo, nivel, minutos, km,"
                + " minutos_baja FROM salida_plan WHERE ciclo_id = ? AND semana = ? ORDER BY orden")) {
            ps.setLong(1, ciclo);
            ps.setInt(2, semana);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String id = rs.getString(1);
                    String fecha = rs.getString(4);
                    DiaPlan dia = new DiaPlan(rs.getInt(2), RolDia.valueOf(rs.getString(3)),
                            fecha == null ? null : LocalDate.parse(fecha));
                    List<Bloque> bloques = new ArrayList<>();
                    List<RangoRitmo> ritmos = new ArrayList<>();
                    List<RangoRitmo> pausas = new ArrayList<>();
                    bloques(c, id, bloques, ritmos, pausas);
                    Salida salida = new Salida(TipoSalida.valueOf(rs.getString(5)), rs.getInt(6), List.copyOf(bloques),
                            List.copyOf(ritmos), java.util.Collections.unmodifiableList(pausas), rs.getDouble(7),
                            rs.getDouble(8), rs.getDouble(9));
                    lista.add(new SesionGenerada(id, dia, salida));
                }
            }
        }
        return List.copyOf(lista);
    }

    private static void bloques(Connection c, String salidaId, List<Bloque> bloques, List<RangoRitmo> ritmos,
                                List<RangoRitmo> pausas) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT zona, minutos, km, repeticiones, zona_pausa, minutos_pausa,"
                + " ritmo_min, ritmo_max, pausa_ritmo_min, pausa_ritmo_max FROM bloque WHERE salida_id = ? ORDER BY orden")) {
            ps.setString(1, salidaId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    bloques.add(new Bloque(rs.getInt(1), doubleONulo(rs, 2), doubleONulo(rs, 3), rs.getInt(4),
                            enteroONulo(rs, 5), doubleONulo(rs, 6)));
                    ritmos.add(new RangoRitmo(rs.getInt(7), rs.getInt(8)));
                    Integer pmin = enteroONulo(rs, 9);
                    pausas.add(pmin == null ? null : new RangoRitmo(pmin, rs.getInt(10)));
                }
            }
        }
    }

    static Double doubleONulo(ResultSet rs, int columna) throws SQLException {
        double v = rs.getDouble(columna);
        return rs.wasNull() ? null : v;
    }

    static Integer enteroONulo(ResultSet rs, int columna) throws SQLException {
        int v = rs.getInt(columna);
        return rs.wasNull() ? null : v;
    }
}
