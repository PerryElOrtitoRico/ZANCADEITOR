package com.running.app.datos;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.running.app.logica.Sesiones;
import com.running.registro.JsonRunning;
import com.running.registro.PlanArchivo;
import com.running.registro.RegistroArchivo;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Planes, registros y preferencias en archivos JSON dentro de una carpeta raíz:
 * {@code planes/<cicloId>.json}, {@code registros/<cicloId>.json} y {@code preferencias.json}.
 * Escritura atómica (temporal + mover) y, si un archivo está dañado, se lo aparta como {@code <nombre>.roto-<epoch ms>}.
 */
public class Almacen {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().serializeNulls().create();

    private final Path raiz;

    public Almacen(Path raiz) {
        this.raiz = raiz;
    }

    // ---------- rutas ----------

    Path archivoPlan(long cicloId) {
        return raiz.resolve("planes").resolve(cicloId + ".json");
    }

    Path archivoRegistro(long cicloId) {
        return raiz.resolve("registros").resolve(cicloId + ".json");
    }

    Path archivoPreferencias() {
        return raiz.resolve("preferencias.json");
    }

    // ---------- disco ----------

    /** Lee un archivo completo como texto UTF-8. */
    static String leerTexto(Path archivo) throws IOException {
        return new String(Files.readAllBytes(archivo), StandardCharsets.UTF_8);
    }

    /** Escribe el texto en un temporal de la misma carpeta y lo mueve sobre el destino (crea la carpeta si falta). */
    static void escribirAtomico(Path destino, String texto) throws IOException {
        Files.createDirectories(destino.getParent());
        Path tmp = destino.resolveSibling(destino.getFileName() + ".tmp");
        Files.write(tmp, texto.getBytes(StandardCharsets.UTF_8));
        Files.move(tmp, destino, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    /** Renombra un archivo dañado a {@code <nombre>.roto-<epoch ms>} (misma carpeta). Si no puede, no hace nada. */
    static void apartarRoto(Path archivo) {
        Path roto = archivo.resolveSibling(archivo.getFileName() + ".roto-" + System.currentTimeMillis());
        try {
            Files.move(archivo, roto, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            // si no se puede apartar, queda donde está
        }
    }

    /** El plan guardado en ese archivo; null si no existe; si está dañado lo aparta y devuelve null. */
    static PlanArchivo leerPlan(Path archivo) {
        if (!Files.exists(archivo)) return null;
        try {
            return JsonRunning.planDeJson(leerTexto(archivo));
        } catch (IOException | IllegalArgumentException e) {
            apartarRoto(archivo);
            return null;
        }
    }

    /** El registro guardado en ese archivo; null si no existe; si está dañado lo aparta y devuelve null. */
    static RegistroArchivo leerRegistro(Path archivo) {
        if (!Files.exists(archivo)) return null;
        try {
            return JsonRunning.registroDeJson(leerTexto(archivo));
        } catch (IOException | IllegalArgumentException e) {
            apartarRoto(archivo);
            return null;
        }
    }

    // ---------- planes y registros ----------

    /**
     * Guarda el plan. Si ya había uno con el mismo {@code cicloId} lo reemplaza y su registro no se toca: recargar el
     * plan después de editarlo en la PC no pierde lo anotado.
     */
    public void guardarPlan(PlanArchivo plan) throws IOException {
        escribirAtomico(archivoPlan(plan.cicloId()), JsonRunning.aJson(plan));
    }

    /** El plan de ese ciclo, o null. */
    public PlanArchivo plan(long cicloId) {
        return leerPlan(archivoPlan(cicloId));
    }

    /** Los planes guardados, ordenados por la fecha de su primera sesión; los archivos dañados se apartan y se saltean. */
    public List<PlanArchivo> planes() {
        List<PlanArchivo> res = new ArrayList<>();
        Path carpeta = raiz.resolve("planes");
        if (!Files.isDirectory(carpeta)) return res;
        List<Path> archivos = new ArrayList<>();
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(carpeta, "*.json")) {
            for (Path p : ds) archivos.add(p);
        } catch (IOException e) {
            return res;
        }
        for (Path p : archivos) {
            PlanArchivo plan = leerPlan(p);
            if (plan != null) res.add(plan);
        }
        res.sort(Comparator.comparing(Sesiones::primeraFecha).thenComparingLong(PlanArchivo::cicloId));
        return res;
    }

    /** El registro de ese ciclo; vacío si todavía no se guardó nada. */
    public RegistroArchivo registro(long cicloId) {
        RegistroArchivo r = leerRegistro(archivoRegistro(cicloId));
        return r != null ? r : new RegistroArchivo(RegistroArchivo.FORMATO, RegistroArchivo.VERSION, List.of());
    }

    public void guardarRegistro(long cicloId, RegistroArchivo registro) throws IOException {
        escribirAtomico(archivoRegistro(cicloId), JsonRunning.aJson(registro));
    }

    /** Borra el plan y su registro; si era el activo, deja {@link #activo()} en null. */
    public void borrarPlan(long cicloId) throws IOException {
        Files.deleteIfExists(archivoPlan(cicloId));
        Files.deleteIfExists(archivoRegistro(cicloId));
        JsonObject o = leerPreferencias();
        if (o.has("activo") && !o.get("activo").isJsonNull() && o.get("activo").getAsLong() == cicloId) {
            o.remove("activo");
            guardarPreferencias(o);
        }
    }

    // ---------- preferencias ----------

    /** Id del plan activo; null si no hay. */
    public Long activo() {
        JsonObject o = leerPreferencias();
        if (!o.has("activo") || o.get("activo").isJsonNull()) return null;
        return o.get("activo").getAsLong();
    }

    /** Deja ese plan como el activo. */
    public void activar(long cicloId) throws IOException {
        JsonObject o = leerPreferencias();
        o.addProperty("activo", cicloId);
        guardarPreferencias(o);
    }

    /** El objeto de preferencias.json; vacío si no existe; si está dañado lo aparta y devuelve uno vacío. */
    JsonObject leerPreferencias() {
        Path p = archivoPreferencias();
        if (!Files.exists(p)) return new JsonObject();
        try {
            JsonElement e = JsonParser.parseString(leerTexto(p));
            if (e.isJsonObject()) return e.getAsJsonObject();
        } catch (IOException | JsonParseException ex) {
            // cae al apartado
        }
        apartarRoto(p);
        return new JsonObject();
    }

    void guardarPreferencias(JsonObject preferencias) throws IOException {
        escribirAtomico(archivoPreferencias(), GSON.toJson(preferencias));
    }

    /** Si el modo oscuro está encendido (por defecto no). */
    public boolean oscuro() {
        JsonObject o = leerPreferencias();
        return o.has("oscuro") && o.get("oscuro").getAsBoolean();
    }

    public void oscuro(boolean oscuro) throws IOException {
        JsonObject o = leerPreferencias();
        o.addProperty("oscuro", oscuro);
        guardarPreferencias(o);
    }
}
