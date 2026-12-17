package com.running.service.datos;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import org.sqlite.SQLiteErrorCode;
import org.sqlite.SQLiteException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/** Archivo SQLite del programa: abre la conexión, crea el esquema y da transacciones a los repositorios. */
public final class Database implements AutoCloseable {

    /** Un trabajo dentro de una transacción. */
    @FunctionalInterface
    interface Trabajo<T> {
        T ejecutar(Connection c) throws SQLException;
    }

    private static final String PERFIL = "CREATE TABLE IF NOT EXISTS perfil (usuario_id INTEGER PRIMARY KEY,"
            + " fcu INTEGER NOT NULL, ritmos_json TEXT NOT NULL, perfil TEXT NOT NULL DEFAULT 'SPEEDSTER')";
    private static final String MARCA = "CREATE TABLE IF NOT EXISTS marca (usuario_id INTEGER NOT NULL, km REAL NOT NULL,"
            + " ritmo_seg_km INTEGER NOT NULL, PRIMARY KEY (usuario_id, km))";

    private static final String[] ESQUEMA = {
            // Los datos del corredor, una fila por usuario: FCU (0 = sin cargar), ritmos de McMillan en JSON
            // ('null' = sin cargar) y perfil de velocidad
            PERFIL,
            // Una sola fila (id = 1): las tablas del método editadas, en JSON; sin fila valen las originales
            "CREATE TABLE IF NOT EXISTS plantilla (id INTEGER PRIMARY KEY CHECK (id = 1), json TEXT NOT NULL)",
            // carrera y semana.semana_carrera quedaron de cuando el plan tenía carrera: ya no se leen
            "CREATE TABLE IF NOT EXISTS ciclo (id INTEGER PRIMARY KEY AUTOINCREMENT, distancia TEXT NOT NULL, carrera TEXT NOT NULL,"
                    + " nivel INTEGER NOT NULL, dias INTEGER NOT NULL, inicio TEXT NOT NULL, bloques_json TEXT NOT NULL,"
                    + " avisos_json TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS semana (ciclo_id INTEGER NOT NULL, numero INTEGER NOT NULL, lunes TEXT NOT NULL,"
                    + " fase TEXT NOT NULL, semana_carrera INTEGER NOT NULL, teoria_km REAL NOT NULL,"
                    + " planilla_km REAL NOT NULL, balance_baja REAL NOT NULL,"
                    + " tipo TEXT NOT NULL DEFAULT 'SUBIDA', PRIMARY KEY (ciclo_id, numero))",
            // fecha solo en la carrera; dia es el número de día (0 en la carrera)
            "CREATE TABLE IF NOT EXISTS salida_plan (id TEXT PRIMARY KEY, ciclo_id INTEGER NOT NULL,"
                    + " semana INTEGER NOT NULL, orden INTEGER NOT NULL, dia INTEGER NOT NULL, rol TEXT NOT NULL,"
                    + " fecha TEXT, tipo TEXT NOT NULL, nivel INTEGER NOT NULL, minutos REAL NOT NULL, km REAL NOT NULL,"
                    + " minutos_baja REAL NOT NULL)",
            "CREATE TABLE IF NOT EXISTS bloque (salida_id TEXT NOT NULL, orden INTEGER NOT NULL, zona INTEGER NOT NULL,"
                    + " minutos REAL, km REAL, repeticiones INTEGER NOT NULL, zona_pausa INTEGER,"
                    + " minutos_pausa REAL, ritmo_min INTEGER NOT NULL, ritmo_max INTEGER NOT NULL,"
                    + " pausa_ritmo_min INTEGER, pausa_ritmo_max INTEGER, PRIMARY KEY (salida_id, orden))",
            // ciclo_id es el ciclo al que se asignó al importar (null si no cayó en ninguno); el id es la clave,
            // así reimportar reemplaza
            "CREATE TABLE IF NOT EXISTS salida_hecha (id TEXT PRIMARY KEY, ciclo_id INTEGER, id_plan TEXT,"
                    + " inicio TEXT NOT NULL, segundos INTEGER NOT NULL, metros INTEGER NOT NULL, fc_media INTEGER,"
                    + " calorias INTEGER, pasos INTEGER, como_termine INTEGER, nota TEXT, origen TEXT NOT NULL,"
                    + " id_actividad TEXT, detalle TEXT, zapatilla_id TEXT)",
            // Lo anotado por sesión del plan (cómo llegué, cómo terminé, nota); el id_plan es la clave, así reimportar
            // reemplaza. ciclo_id es el ciclo de la sesión (null si ya no existe)
            "CREATE TABLE IF NOT EXISTS anotacion_sesion (id_plan TEXT PRIMARY KEY, ciclo_id INTEGER,"
                    + " como_llegue INTEGER, como_termine INTEGER, nota TEXT)",
            // Marcas cargadas a mano: distancia en km y ritmo en s/km
            MARCA,
            // Fecha y hora de exportación del registro más nuevo importado de cada ciclo del celular
            "CREATE TABLE IF NOT EXISTS registro_importado (ciclo_id INTEGER PRIMARY KEY, exportado TEXT NOT NULL)",
            // Semanas del plan para las que ya se decidió el ajuste de volumen (aplicado = 1) o se dejó igual (0)
            "CREATE TABLE IF NOT EXISTS ajuste_semana (ciclo_id INTEGER NOT NULL, semana INTEGER NOT NULL,"
                    + " aplicado INTEGER NOT NULL, PRIMARY KEY (ciclo_id, semana))",
            // usos: nombres de UsoZapatilla separados por comas
            "CREATE TABLE IF NOT EXISTS zapatilla (id TEXT PRIMARY KEY, marca TEXT NOT NULL, modelo TEXT NOT NULL,"
                    + " usos TEXT NOT NULL, km_maximos REAL NOT NULL, km_previos REAL NOT NULL DEFAULT 0)",
    };

    private final Connection conexion;
    private final Path archivo;

    private Database(Connection conexion, Path archivo) {
        this.conexion = conexion;
        this.archivo = archivo;
    }

    /** El archivo de la base (absoluto). */
    Path archivo() {
        return archivo;
    }

    /** {@code $XDG_DATA_HOME/running/running.db}, o {@code ~/.local/share/running/running.db}. Siempre absoluta. */
    public static Path rutaPorDefecto() {
        return rutaPorDefecto(System.getenv("XDG_DATA_HOME"), Path.of(System.getProperty("user.home")));
    }

    /** Como {@link #rutaPorDefecto()} con los valores a la vista; un XDG_DATA_HOME relativo o vacío se ignora. */
    static Path rutaPorDefecto(String xdgDataHome, Path home) {
        Path base = null;
        if (xdgDataHome != null && !xdgDataHome.isBlank()) {
            Path xdg = Path.of(xdgDataHome);
            if (xdg.isAbsolute()) base = xdg;
        }
        if (base == null) base = home.resolve(".local").resolve("share");
        return base.toAbsolutePath().resolve("running").resolve("running.db");
    }

    public static Database abrir(Path archivo) throws IOException, SQLException {
        Path absoluto = archivo.toAbsolutePath();
        Files.createDirectories(absoluto.getParent());
        try {
            return preparar(absoluto);
        } catch (SQLException e) {
            if (!estaDanada(e) || !Files.exists(absoluto)) throw e;
            // El original no se toca: se copia para que el usuario pueda recuperarlo
            String sello = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
            Path respaldo = absoluto.resolveSibling(absoluto.getFileName() + ".danado-" + sello);
            Files.copy(absoluto, respaldo, StandardCopyOption.REPLACE_EXISTING);
            throw new SQLException("No se pudo abrir la base de datos " + absoluto + ": el archivo está dañado. "
                    + "Se guardó una copia en " + respaldo + " y el original quedó como estaba.", e);
        }
    }

    private static Database preparar(Path absoluto) throws SQLException {
        Connection c = DriverManager.getConnection("jdbc:sqlite:" + absoluto);
        try {
            try (Statement st = c.createStatement()) {
                // Una base nueva no tiene nada que proteger; una con tablas y sin usuario se copia antes de tocarla
                boolean migrarPerfiles = !Migracion.existeTabla(st, "usuario");
                if (migrarPerfiles && hayTablas(st)) copiarAntesDePerfiles(absoluto);
                long ultimoCiclo = Migracion.aVersion2(absoluto, c);
                c.setAutoCommit(false);
                for (String sql : ESQUEMA) st.execute(sql);
                agregarColumna(st, "salida_hecha", "detalle", "TEXT");
                agregarColumna(st, "salida_hecha", "zapatilla_id", "TEXT");
                agregarColumna(st, "semana", "tipo", "TEXT NOT NULL DEFAULT 'SUBIDA'");
                // Siempre, no solo al migrar: una tabla recreada por ESQUEMA nace sin la columna. El DEFAULT 1 es
                // solo para las filas viejas: todo INSERT en estas tablas tiene que grabar su usuario_id
                for (String tabla : new String[]{"ciclo", "salida_hecha", "anotacion_sesion", "zapatilla"}) {
                    agregarColumna(st, tabla, "usuario_id", "INTEGER NOT NULL DEFAULT 1");
                }
                if (migrarPerfiles) aPerfiles(st);
                if (ultimoCiclo > 0) {
                    st.execute("DELETE FROM sqlite_sequence WHERE name = 'ciclo'");
                    st.execute("INSERT INTO sqlite_sequence (name, seq) VALUES ('ciclo', " + ultimoCiclo + ")");
                }
                st.execute("INSERT OR IGNORE INTO perfil (usuario_id, fcu, ritmos_json, perfil)"
                        + " VALUES (1, 0, 'null', 'SPEEDSTER')");
                st.execute("PRAGMA user_version = " + Migracion.VERSION);
                c.commit();
                c.setAutoCommit(true);
            }
            return new Database(c, absoluto);
        } catch (SQLException e) {
            if (!c.getAutoCommit()) c.rollback();
            c.close();
            throw e;
        }
    }

    /**
     * Pasa a varios perfiles (16/12/2026): crea el usuario 1 «Franco» y le asigna todo lo que había. {@code perfil} y
     * {@code marca} se reconstruyen porque cambian de clave. Corre dentro de la transacción de {@link #preparar}.
     */
    private static void aPerfiles(Statement st) throws SQLException {
        if (!Migracion.existeColumna(st, "perfil", "usuario_id")) {
            st.execute("ALTER TABLE perfil RENAME TO perfil_viejo");
            st.execute(PERFIL);
            st.execute("INSERT INTO perfil (usuario_id, fcu, ritmos_json, perfil)"
                    + " SELECT 1, fcu, ritmos_json, perfil FROM perfil_viejo");
            st.execute("DROP TABLE perfil_viejo");
        }
        if (!Migracion.existeColumna(st, "marca", "usuario_id")) {
            st.execute("ALTER TABLE marca RENAME TO marca_vieja");
            st.execute(MARCA);
            st.execute("INSERT INTO marca (usuario_id, km, ritmo_seg_km) SELECT 1, km, ritmo_seg_km FROM marca_vieja");
            st.execute("DROP TABLE marca_vieja");
        }
        st.execute("CREATE TABLE usuario (id INTEGER PRIMARY KEY AUTOINCREMENT, nombre TEXT NOT NULL)");
        st.execute("INSERT INTO usuario (id, nombre) VALUES (1, 'Franco')");
    }

    private static boolean hayTablas(Statement st) throws SQLException {
        try (java.sql.ResultSet rs = st.executeQuery("SELECT 1 FROM sqlite_master WHERE type = 'table'")) {
            return rs.next();
        }
    }

    private static void copiarAntesDePerfiles(Path archivo) throws SQLException {
        String sello = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        Path destino = archivo.resolveSibling(archivo.getFileName() + ".antes-de-perfiles-" + sello);
        try {
            Files.copy(archivo, destino, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new SQLException("No se pudo copiar la base antes de pasarla a perfiles a " + destino + ": "
                    + e.getMessage(), e);
        }
    }

    /** Agrega la columna si una base de antes no la tiene (el detalle del TCX llegó el 29/11/2026). */
    private static void agregarColumna(Statement st, String tabla, String columna, String tipo) throws SQLException {
        try (java.sql.ResultSet rs = st.executeQuery("PRAGMA table_info(" + tabla + ")")) {
            while (rs.next()) {
                if (columna.equals(rs.getString("name"))) return;
            }
        }
        st.execute("ALTER TABLE " + tabla + " ADD COLUMN " + columna + " " + tipo);
    }

    private static boolean estaDanada(SQLException e) {
        int codigo = e instanceof SQLiteException s ? s.getResultCode().code : e.getErrorCode();
        int primario = codigo & 0xFF;
        return primario == SQLiteErrorCode.SQLITE_NOTADB.code || primario == SQLiteErrorCode.SQLITE_CORRUPT.code;
    }

    public Connection conexion() {
        return conexion;
    }

    /** Ejecuta el trabajo en una transacción: si falla, no queda nada a medias. */
    <T> T transaccion(Trabajo<T> trabajo) throws SQLException {
        boolean auto = conexion.getAutoCommit();
        conexion.setAutoCommit(false);
        try {
            T resultado = trabajo.ejecutar(conexion);
            conexion.commit();
            return resultado;
        } catch (SQLException | RuntimeException e) {
            conexion.rollback();
            throw e;
        } finally {
            conexion.setAutoCommit(auto);
        }
    }

    @Override
    public void close() throws SQLException {
        conexion.close();
    }
}
