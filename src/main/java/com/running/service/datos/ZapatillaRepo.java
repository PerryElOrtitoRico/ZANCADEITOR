package com.running.service.datos;

import com.running.model.Zapatilla;
import com.running.registro.Calzado;
import com.running.registro.UsoZapatilla;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Las zapatillas del corredor y los km que lleva cada una según las salidas importadas. */
public final class ZapatillaRepo {

    private final Database db;
    private final long usuario;

    public ZapatillaRepo(Database db, long usuario) {
        this.db = db;
        this.usuario = usuario;
    }

    public List<Zapatilla> listar() throws SQLException {
        List<Zapatilla> lista = new ArrayList<>();
        try (PreparedStatement ps = db.conexion().prepareStatement("SELECT id, marca, modelo, usos, km_maximos, km_previos"
                + " FROM zapatilla WHERE usuario_id = ? ORDER BY marca, modelo, id")) {
            ps.setLong(1, usuario);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                List<UsoZapatilla> usos = rs.getString(4).isEmpty() ? List.of()
                        : Arrays.stream(rs.getString(4).split(",")).map(UsoZapatilla::valueOf).toList();
                lista.add(new Zapatilla(rs.getString(1), rs.getString(2), rs.getString(3), usos, rs.getDouble(5),
                        rs.getDouble(6)));
            }
        }
        return List.copyOf(lista);
    }

    /** Inserta o actualiza (con id null genera uno); devuelve la guardada. */
    public Zapatilla guardar(Zapatilla z) throws SQLException {
        if (z.marca() == null || z.marca().isBlank()) throw new IllegalArgumentException("La marca no puede estar vacía.");
        if (z.modelo() == null || z.modelo().isBlank()) throw new IllegalArgumentException("El modelo no puede estar vacío.");
        if (z.usos() == null || z.usos().isEmpty()) throw new IllegalArgumentException("Elegí al menos un uso.");
        if (!(z.kmMaximos() > 0)) throw new IllegalArgumentException("Los km máximos tienen que ser mayores a 0.");
        if (!(z.kmPrevios() >= 0)) throw new IllegalArgumentException("Los km previos no pueden ser negativos.");
        Zapatilla g = new Zapatilla(z.id() == null ? UUID.randomUUID().toString() : z.id(), z.marca().strip(),
                z.modelo().strip(), List.copyOf(z.usos()), z.kmMaximos(), z.kmPrevios());
        try (PreparedStatement ps = db.conexion().prepareStatement("SELECT 1 FROM zapatilla WHERE id = ? AND usuario_id <> ?")) {
            ps.setString(1, g.id());
            ps.setLong(2, usuario);
            if (ps.executeQuery().next()) throw new IllegalArgumentException("La zapatilla es de otro perfil.");
        }
        try (PreparedStatement ps = db.conexion().prepareStatement("INSERT OR REPLACE INTO zapatilla (id, marca, modelo,"
                + " usos, km_maximos, km_previos, usuario_id) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, g.id());
            ps.setString(2, g.marca());
            ps.setString(3, g.modelo());
            ps.setString(4, String.join(",", g.usos().stream().map(UsoZapatilla::name).toList()));
            ps.setDouble(5, g.kmMaximos());
            ps.setDouble(6, g.kmPrevios());
            ps.setLong(7, usuario);
            ps.executeUpdate();
        }
        return g;
    }

    /** Borra la zapatilla; las salidas conservan su id y dejan de coincidir. */
    public void borrar(String id) throws SQLException {
        try (PreparedStatement ps = db.conexion().prepareStatement("DELETE FROM zapatilla WHERE id = ? AND usuario_id = ?")) {
            ps.setString(1, id);
            ps.setLong(2, usuario);
            ps.executeUpdate();
        }
    }

    /** Por zapatilla: km previos más los de las salidas importadas del mismo perfil que la usaron. */
    public Map<String, Double> kmHechos() throws SQLException {
        Map<String, Double> km = new LinkedHashMap<>();
        try (PreparedStatement ps = db.conexion().prepareStatement("SELECT z.id, z.km_previos + COALESCE(SUM(s.metros), 0) / 1000.0"
                + " FROM zapatilla z LEFT JOIN salida_hecha s ON s.zapatilla_id = z.id AND s.usuario_id = z.usuario_id"
                + " WHERE z.usuario_id = ? GROUP BY z.id")) {
            ps.setLong(1, usuario);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) km.put(rs.getString(1), rs.getDouble(2));
        }
        return km;
    }

    /** Por id, «Marca Modelo» de cada zapatilla: para mostrar (sin editar) con cuál se hizo una salida. */
    public Map<String, String> nombres() throws SQLException {
        Map<String, String> nombres = new LinkedHashMap<>();
        for (Zapatilla z : listar()) nombres.put(z.id(), z.marca() + " " + z.modelo());
        return nombres;
    }

    /** Los ids de las salidas que suma {@link #kmHechos()} (las que usaron una zapatilla que existe), de cualquier ciclo. */
    public List<String> idsContados() throws SQLException {
        List<String> ids = new ArrayList<>();
        try (PreparedStatement ps = db.conexion().prepareStatement("SELECT id FROM salida_hecha WHERE usuario_id = ?"
                + " AND zapatilla_id IN (SELECT id FROM zapatilla WHERE usuario_id = ?) ORDER BY id")) {
            ps.setLong(1, usuario);
            ps.setLong(2, usuario);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) ids.add(rs.getString(1));
        }
        return List.copyOf(ids);
    }

    /**
     * Para las tarjetas: primero las activas de la más gastada a la menos (km hechos / km máximos, lo que muestra el
     * anillo; empate por km), después las jubiladas con el mismo orden.
     */
    public static List<Zapatilla> ordenarParaTarjetas(List<Zapatilla> zapatillas, Map<String, Double> kmHechos) {
        Comparator<Zapatilla> porDesgaste = Comparator.comparingDouble((Zapatilla z) -> km(z, kmHechos) / z.kmMaximos())
                .thenComparingDouble(z -> km(z, kmHechos));
        return zapatillas.stream()
                .sorted(Comparator.comparing((Zapatilla z) -> Calzado.jubilada(km(z, kmHechos), z.kmMaximos()))
                        .thenComparing(porDesgaste.reversed()))
                .toList();
    }

    /** Km hechos de la zapatilla; si todavía no figura en el mapa, sus km previos. */
    public static double km(Zapatilla z, Map<String, Double> kmHechos) {
        return kmHechos.getOrDefault(z.id(), z.kmPrevios());
    }

    /** Carpeta de las fotos: hermana del archivo de la base, nunca el directorio actual. */
    public Path carpetaFotos() {
        return db.archivo().resolveSibling("zapatillas");
    }
}
