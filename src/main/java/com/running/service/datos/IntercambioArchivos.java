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

/**
 * Los archivos que van y vienen del celular: el plan que se exporta y el registro que se importa. Un archivo que
 * no sirve lanza {@link IllegalArgumentException} con un mensaje listo para mostrar y no cambia nada.
 */
public final class IntercambioArchivos {

    /**
     * Resultado de importar: las salidas que traía el archivo, cuántas se omitieron por ser de otro ciclo y cuántas
     * venían borradas. {@code registro} es el archivo leído (null si no se lo guardó).
     */
    public record Importacion(int total, int omitidas, int borradas, RegistroArchivo registro) {
        public Importacion(int total, int omitidas) {
            this(total, omitidas, 0, null);
        }

        public String mensaje() {
            if (total == 0) return "El archivo no tiene salidas.";
            int nuevas = total - omitidas - borradas;
            java.util.List<String> frases = new java.util.ArrayList<>();
            if (nuevas > 0) {
                frases.add(nuevas == 1 ? "Se importó 1 salida." : "Se importaron " + nuevas + " salidas.");
            }
            if (borradas > 0) {
                frases.add(borradas == 1 ? "Se aplicó el borrado de 1 salida."
                        : "Se aplicó el borrado de " + borradas + " salidas.");
            }
            if (omitidas > 0) {
                frases.add((omitidas == 1 ? "Se omitió 1 salida" : "Se omitieron " + omitidas)
                        + " por ser de otro ciclo.");
            }
            return String.join(" ", frases);
        }
    }

    private IntercambioArchivos() {}

    /** Escribe el plan para el celular ({@code running-plan}). */
    public static void exportarPlan(long cicloId, PlanGenerado plan, java.util.List<Zona> zonas, Path destino) {
        String json = JsonRunning.aJson(ArmadorPlan.armar(cicloId, plan, zonas));
        guardar(destino, json.getBytes(StandardCharsets.UTF_8));
    }

    /** Lee un {@code running-registro} y lo agrega a la base; no importa nada si el archivo no sirve. */
    public static Importacion importarRegistro(Path origen, RegistroRepo repo) throws SQLException {
        String texto;
        try {
            texto = Files.readString(origen, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalArgumentException("No se pudo leer el archivo " + origen + ".", e);
        }
        RegistroArchivo registro = JsonRunning.registroDeJson(texto);
        for (SalidaRegistro s : registro.salidas()) validar(s);
        RegistroRepo.Resultado r = repo.importar(registro);
        return new Importacion(registro.salidas().size(), r.omitidas(), r.borradas(), registro);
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
