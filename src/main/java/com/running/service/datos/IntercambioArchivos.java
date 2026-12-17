package com.running.service.datos;

import com.running.model.PlanGenerado;
import com.running.model.Zona;
import com.running.registro.JsonRunning;
import com.running.registro.RegistroArchivo;
import com.running.registro.SalidaRegistro;
import com.running.service.calculo.ArmadorPlan;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * Los archivos que van y vienen del celular: el plan que se exporta y el registro que se importa. Un archivo que
 * no sirve lanza {@link IllegalArgumentException} con un mensaje listo para mostrar y no cambia nada.
 */
public final class IntercambioArchivos {

    /**
     * Resultado de importar: las salidas que traía el archivo, cuántas se omitieron por ser de otro ciclo, cuántas
     * venían borradas, cuántas quedaron sin ciclo y cuántas se guardaron en cada ciclo. {@code registro} es el
     * archivo leído (null si no se lo guardó) y {@code deOtroPerfil} las que ya eran de otro perfil y no se tocaron.
     */
    public record Importacion(int total, int omitidas, int borradas, int sinCiclo, SortedMap<Long, Integer> porCiclo,
                              RegistroArchivo registro, int deOtroPerfil) {
        public Importacion(int total, int omitidas, int borradas, int sinCiclo, SortedMap<Long, Integer> porCiclo,
                           RegistroArchivo registro) {
            this(total, omitidas, borradas, sinCiclo, porCiclo, registro, 0);
        }

        public Importacion(int total, int omitidas, int borradas, RegistroArchivo registro) {
            this(total, omitidas, borradas, 0, new TreeMap<>(), registro);
        }

        public Importacion(int total, int omitidas) {
            this(total, omitidas, 0, null);
        }

        public String mensaje() {
            if (total == 0) return "El archivo no tiene salidas.";
            int nuevas = total - omitidas - borradas - deOtroPerfil;
            int conCiclo = porCiclo.values().stream().mapToInt(Integer::intValue).sum();
            List<String> frases = new ArrayList<>();
            if (conCiclo > 0) {
                frases.add(salidas(conCiclo) + aCiclos());
            } else if (sinCiclo == 0 && nuevas > 0) {
                frases.add(salidas(nuevas) + ".");
            }
            if (sinCiclo > 0) {
                frases.add((sinCiclo == 1 ? "1 salida quedó" : sinCiclo + " salidas quedaron")
                        + " sin ciclo: su fecha no cae en ninguno de los ciclos guardados.");
            }
            if (borradas > 0) {
                frases.add(borradas == 1 ? "Se aplicó el borrado de 1 salida."
                        : "Se aplicó el borrado de " + borradas + " salidas.");
            }
            if (omitidas > 0) {
                frases.add((omitidas == 1 ? "Se omitió 1 salida" : "Se omitieron " + omitidas)
                        + " por ser de otro ciclo.");
            }
            if (deOtroPerfil > 0) {
                frases.add(deOtroPerfil == 1 ? "1 salida es de otro perfil y no se importó."
                        : deOtroPerfil + " salidas son de otro perfil y no se importaron.");
            }
            return String.join(" ", frases);
        }

        private static String salidas(int n) {
            return n == 1 ? "Se importó 1 salida" : "Se importaron " + n + " salidas";
        }

        /** « al ciclo 7.» o, con varios, «: 3 al ciclo 7 y 2 al ciclo 8.» */
        private String aCiclos() {
            if (porCiclo.size() == 1) return " al ciclo " + porCiclo.firstKey() + ".";
            List<String> partes = new ArrayList<>();
            porCiclo.forEach((ciclo, n) -> partes.add(n + " al ciclo " + ciclo));
            String ultima = partes.remove(partes.size() - 1);
            return ": " + (partes.isEmpty() ? ultima : String.join(", ", partes) + " y " + ultima) + ".";
        }
    }

    /** Prefijo de los registros que el celular sube al buzón del Panel: {@code zancadeitor-registro-<cicloId>}. */
    public static final String PREFIJO_REGISTRO_BUZON = "zancadeitor-registro-";

    /** Nombre del plan en el buzón del Panel: {@code zancadeitor-plan-<cicloId>}. */
    public static String nombrePlanBuzon(long cicloId) {
        return "zancadeitor-plan-" + cicloId;
    }

    private IntercambioArchivos() {}

    /** Escribe el plan para el celular ({@code running-plan}). */
    public static void exportarPlan(long cicloId, PlanGenerado plan, java.util.List<Zona> zonas, Path destino) {
        exportarPlan(cicloId, plan, zonas, java.util.List.of(), java.util.List.of(), destino);
    }

    /** Igual, con el calzado y las salidas ya contadas en sus km. */
    public static void exportarPlan(long cicloId, PlanGenerado plan, java.util.List<Zona> zonas,
                                    java.util.List<com.running.registro.ZapatillaPlan> calzado,
                                    java.util.List<String> salidasContadas, Path destino) {
        String json = JsonRunning.aJson(ArmadorPlan.armar(cicloId, plan, zonas, calzado, salidasContadas));
        guardar(destino, json.getBytes(StandardCharsets.UTF_8));
    }

    /** Lee un {@code running-registro} y lo agrega a la base; no importa nada si el archivo no sirve. */
    public static Importacion importarRegistro(Path origen, RegistroRepo repo) throws SQLException {
        return importarRegistro(leerRegistro(origen), repo);
    }

    /** Lee y valida un {@code running-registro} sin tocar la base. */
    public static RegistroArchivo leerRegistro(Path origen) {
        String texto;
        try {
            texto = Files.readString(origen, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalArgumentException("No se pudo leer el archivo " + origen + ".", e);
        }
        return leerRegistro(texto);
    }

    /** Lee y valida el texto de un {@code running-registro} (por ejemplo el que bajó del Panel). */
    public static RegistroArchivo leerRegistro(String texto) {
        RegistroArchivo registro = JsonRunning.registroDeJson(texto);
        validar(registro);
        return registro;
    }

    /** Comprueba que cada salida del registro tenga id y una fecha de inicio válida. */
    public static void validar(RegistroArchivo registro) {
        for (SalidaRegistro s : registro.salidas()) validar(s);
    }

    /**
     * Lo que pasó con un archivo traído del celular: {@code importacion} si se importó; si no, {@code omitido} dice por
     * qué (exactamente uno de los dos es no nulo).
     */
    public record Traido(String nombre, Importacion importacion, String omitido) {}

    /**
     * Importa los registros ya bajados (nombre → JSON). Saltea, sin tocar nada, los que no sirven y los más viejos que el
     * último importado de su ciclo, y los de un ciclo de otro perfil. Un error de la base corta y se propaga.
     */
    public static List<Traido> importarDeTextos(java.util.Map<String, String> textos, RegistroRepo repo)
            throws SQLException {
        List<Traido> res = new ArrayList<>();
        for (var e : textos.entrySet()) {
            RegistroArchivo registro;
            try {
                registro = leerRegistro(e.getValue());
            } catch (IllegalArgumentException ex) {
                res.add(new Traido(e.getKey(), null, "no sirve: " + ex.getMessage()));
                continue;
            }
            if (repo.esMasViejoQueElImportado(registro)) {
                res.add(new Traido(e.getKey(), null, "es más viejo que el último importado"));
                continue;
            }
            if (repo.yaImportado(registro)) {
                res.add(new Traido(e.getKey(), null, "ya estaba importado"));
                continue;
            }
            try {
                res.add(new Traido(e.getKey(), importarRegistro(registro, repo), null));
            } catch (RegistroDeOtroPerfilException ex) {
                // Sin el punto final: la pantalla lo agrega al armar la línea
                res.add(new Traido(e.getKey(), null, ex.getMessage().replaceFirst("\\.$", "")));
            }
        }
        return res;
    }

    /** Agrega a la base un registro ya leído con {@link #leerRegistro}. */
    public static Importacion importarRegistro(RegistroArchivo registro, RegistroRepo repo) throws SQLException {
        RegistroRepo.Resultado r = repo.importar(registro);
        return new Importacion(registro.salidas().size(), r.omitidas(), r.borradas(), r.sinCiclo(), r.porCiclo(),
                registro, r.deOtroPerfil());
    }

    /** Escribe a un temporal y lo reemplaza, así un corte no deja el archivo a medias. */
    public static void guardar(Path destino, byte[] contenido) {
        Path absoluto = destino.toAbsolutePath();
        Path temporal = null;
        try {
            // Un temporal común (no createTempFile, que lo deja legible solo por el dueño): el archivo es para llevarlo
            temporal = absoluto.resolveSibling(absoluto.getFileName() + ".tmp");
            Files.write(temporal, contenido);
            try {
                Files.move(temporal, absoluto, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporal, absoluto, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            if (temporal != null) {
                try {
                    Files.deleteIfExists(temporal);
                } catch (IOException ignorada) {
                    // queda el original del error
                }
            }
            throw new IllegalArgumentException("No se pudo guardar el archivo " + destino + ": " + e.getMessage(), e);
        }
    }

    private static void validar(SalidaRegistro s) {
        if (s == null || s.id() == null || s.id().isBlank()) {
            throw new IllegalArgumentException("El archivo tiene una salida sin id.");
        }
        try {
            LocalDate.parse(s.inicio().substring(0, 10));
        } catch (DateTimeParseException | IndexOutOfBoundsException | NullPointerException e) {
            throw new IllegalArgumentException("La salida " + s.id() + " tiene una fecha de inicio inválida: "
                    + s.inicio() + ".", e);
        }
    }
}
