package com.running.app.datos;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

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

    // ---------- preferencias ----------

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
