package com.running.app.datos;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.running.app.logica.Sesiones;
import com.running.registro.JsonRunning;
import com.running.registro.PlanArchivo;
import com.running.registro.RegistroArchivo;

import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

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

    /**
     * Escribe el texto en un temporal de la misma carpeta, lo fuerza a disco y lo mueve sobre el destino (crea la carpeta
     * si falta). Si algo falla, el temporal se borra y el destino queda como estaba.
     */
    static void escribirAtomico(Path destino, String texto) throws IOException {
        Files.createDirectories(destino.getParent());
        Path tmp = destino.resolveSibling(destino.getFileName() + ".tmp");
        try {
            try (FileOutputStream out = new FileOutputStream(tmp.toFile())) {
                out.write(texto.getBytes(StandardCharsets.UTF_8));
                out.flush();
                out.getChannel().force(true);
            }
            Files.move(tmp, destino, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | RuntimeException e) {
            try {
                Files.deleteIfExists(tmp);
            } catch (IOException ignorada) {
                // el original es el error que importa
            }
            throw e;
        }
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

    /** true si el texto es un JSON con un {@code version} mayor que el que entiende esta app. */
    private static boolean esVersionNueva(String texto, int versionMaxima) {
        try {
            return JsonParser.parseString(texto).getAsJsonObject().get("version").getAsInt() > versionMaxima;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /**
     * El plan guardado en ese archivo; null si no existe. Solo si el contenido está dañado se aparta; un error de lectura
     * o una versión más nueva dejan el archivo donde está (y devuelven null).
     */
    static PlanArchivo leerPlan(Path archivo) {
        if (!Files.exists(archivo)) return null;
        String texto;
        try {
            texto = leerTexto(archivo);
        } catch (IOException e) {
            return null;
        }
        try {
            return JsonRunning.planDeJson(texto);
        } catch (IllegalArgumentException e) {
            if (!esVersionNueva(texto, PlanArchivo.VERSION)) apartarRoto(archivo);
            return null;
        }
    }

    /**
     * El registro guardado en ese archivo; null si no existe; si el contenido está dañado lo aparta y devuelve null.
     *
     * @throws RegistroIlegibleException ante un error de lectura o una versión más nueva: no se aparta nada
     */
    static RegistroArchivo leerRegistro(Path archivo) {
        if (!Files.exists(archivo)) return null;
        String texto;
        try {
            texto = leerTexto(archivo);
        } catch (IOException e) {
            throw new RegistroIlegibleException("No se pudo leer el registro (" + e.getMessage()
                    + "). No se tocó nada: probá de nuevo.", e);
        }
        try {
            return JsonRunning.registroDeJson(texto);
        } catch (IllegalArgumentException e) {
            if (esVersionNueva(texto, RegistroArchivo.VERSION)) {
                throw new RegistroIlegibleException("El registro guardado es de una versión más nueva de ZANCADEITOR que esta app. "
                        + "No se tocó nada: actualizá la app.", e);
            }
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

    /** Guarda el registro y deja ese ciclo pendiente de subir al Panel (ver {@link #pendientesPanel()}). */
    public void guardarRegistro(long cicloId, RegistroArchivo registro) throws IOException {
        escribirAtomico(archivoRegistro(cicloId), JsonRunning.aJson(registro));
        marcarPendientePanel(cicloId, true);
    }

    /** Borra el plan pero conserva su registro (lo hecho no se pierde); si era el activo, deja {@link #activo()} en null. */
    public synchronized void borrarPlan(long cicloId) throws IOException {
        Files.deleteIfExists(archivoPlan(cicloId));
        JsonObject o = leerPreferencias();
        Long activo = activoDe(o);
        if (activo != null && activo == cicloId) {
            o.remove("activo");
            guardarPreferencias(o);
        }
    }

    // ---------- preferencias ----------

    /** Id del plan activo; null si no hay. */
    public Long activo() {
        return activoDe(leerPreferencias());
    }

    private static Long activoDe(JsonObject o) {
        try {
            if (!o.has("activo")) return null;
            return o.get("activo").getAsLong();
        } catch (RuntimeException e) {
            return null; // dañado (texto, lista, null): se lo trata como si no hubiera plan activo
        }
    }

    /** Deja ese plan como el activo. */
    public synchronized void activar(long cicloId) throws IOException {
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
        try {
            return o.has("oscuro") && o.get("oscuro").getAsBoolean();
        } catch (RuntimeException e) {
            return false;
        }
    }

    public synchronized void oscuro(boolean oscuro) throws IOException {
        JsonObject o = leerPreferencias();
        o.addProperty("oscuro", oscuro);
        guardarPreferencias(o);
    }

    // ---------- grabación ----------

    /** Carpeta de los TCX grabados por la app ({@code files/grabaciones}); la crea si no existe. */
    public java.io.File carpetaGrabaciones() {
        java.io.File f = raiz.resolve("grabaciones").toFile();
        //noinspection ResultOfMethodCallIgnored
        f.mkdirs();
        return f;
    }

    /** El diario de la grabación en curso ({@code files/grabacion-en-curso.txt}). */
    public java.io.File archivoDiario() {
        return raiz.resolve("grabacion-en-curso.txt").toFile();
    }

    /** Qué dice la voz al grabar; la de por defecto si no se configuró o no se puede leer. */
    public com.running.app.grabacion.ConfigVoz configVoz() {
        JsonObject o = leerPreferencias();
        try {
            if (o.has("configVoz")) {
                com.running.app.grabacion.ConfigVoz c = GSON.fromJson(o.get("configVoz"),
                        com.running.app.grabacion.ConfigVoz.class);
                if (c != null) return c;
            }
        } catch (RuntimeException ignorada) {
            // configuración rota: vale la de por defecto
        }
        return com.running.app.grabacion.ConfigVoz.porDefecto();
    }

    public synchronized void configVoz(com.running.app.grabacion.ConfigVoz config) throws IOException {
        JsonObject o = leerPreferencias();
        o.add("configVoz", GSON.toJsonTree(config));
        guardarPreferencias(o);
    }

    /** Dirección Bluetooth de la banda de FC elegida; null si no hay. */
    public String bandaFc() {
        return texto(leerPreferencias(), "bandaFc");
    }

    /** Nombre de la banda (para mostrar); null si no hay. */
    public String nombreBandaFc() {
        return texto(leerPreferencias(), "nombreBandaFc");
    }

    /** Guarda la banda; con {@code direccion} null la olvida. */
    public synchronized void bandaFc(String direccion, String nombre) throws IOException {
        JsonObject o = leerPreferencias();
        if (direccion == null) {
            o.remove("bandaFc");
            o.remove("nombreBandaFc");
        } else {
            o.addProperty("bandaFc", direccion);
            o.addProperty("nombreBandaFc", nombre);
        }
        guardarPreferencias(o);
    }

    // ---------- RunnerUp ----------

    /** URI (texto) de la carpeta de RunnerUp elegida; null si no hay. */
    public String carpetaRunnerUp() {
        return texto(leerPreferencias(), "carpetaRunnerUp");
    }

    public synchronized void carpetaRunnerUp(String uri) throws IOException {
        JsonObject o = leerPreferencias();
        o.addProperty("carpetaRunnerUp", uri);
        guardarPreferencias(o);
    }

    /** Claves {@code nombre|modificado} de los archivos de RunnerUp ya avisados (o ignorados). */
    public Set<String> vistosRunnerUp() {
        return new HashSet<>(lista(leerPreferencias(), "vistosRunnerUp"));
    }

    public synchronized void marcarVistosRunnerUp(Collection<String> claves) throws IOException {
        JsonObject o = leerPreferencias();
        Set<String> todos = new LinkedHashSet<>(lista(o, "vistosRunnerUp"));
        todos.addAll(claves);
        JsonArray a = new JsonArray();
        for (String c : todos) a.add(c);
        o.add("vistosRunnerUp", a);
        guardarPreferencias(o);
    }

    // ---------- Panel ----------

    /** Dirección del Panel; null si no está configurada. */
    public String panelUrl() {
        return texto(leerPreferencias(), "panelUrl");
    }

    /** Token del Panel; null si no está configurado. Nunca se muestra ni se escribe en un log. */
    public String panelToken() {
        return texto(leerPreferencias(), "panelToken");
    }

    public synchronized void panel(String url, String token) throws IOException {
        JsonObject o = leerPreferencias();
        o.addProperty("panelUrl", url);
        o.addProperty("panelToken", token);
        guardarPreferencias(o);
    }

    /** Ciclos con registro por subir al Panel (archivo {@code pendientes-panel.json}, aparte del registro). */
    public synchronized Set<Long> pendientesPanel() {
        Set<Long> res = new TreeSet<>();
        Path p = raiz.resolve("pendientes-panel.json");
        if (!Files.exists(p)) return res;
        try {
            for (JsonElement e : JsonParser.parseString(leerTexto(p)).getAsJsonArray()) res.add(e.getAsLong());
        } catch (IOException | RuntimeException e) {
            // ilegible: se trata como vacío (el próximo guardado lo vuelve a marcar)
        }
        return res;
    }

    public synchronized void marcarPendientePanel(long cicloId, boolean pendiente) throws IOException {
        Set<Long> ciclos = pendientesPanel();
        if (!(pendiente ? ciclos.add(cicloId) : ciclos.remove(cicloId))) return;
        JsonArray a = new JsonArray();
        for (Long c : ciclos) a.add(c);
        escribirAtomico(raiz.resolve("pendientes-panel.json"), a.toString());
    }

    /** La huella de lo último que se mandó al Panel de esa salida; null si nunca se mandó (archivo {@code huellas-panel.json}). */
    public synchronized String huellaPanel(String idSalida) {
        Path p = raiz.resolve("huellas-panel.json");
        if (!Files.exists(p)) return null;
        try {
            return texto(JsonParser.parseString(leerTexto(p)).getAsJsonObject(), idSalida);
        } catch (IOException | RuntimeException e) {
            return null; // ilegible: se manda de nuevo y el Panel hace upsert
        }
    }

    public synchronized void huellaPanel(String idSalida, String huella) throws IOException {
        Path p = raiz.resolve("huellas-panel.json");
        JsonObject o = new JsonObject();
        if (Files.exists(p)) {
            try {
                o = JsonParser.parseString(leerTexto(p)).getAsJsonObject();
            } catch (RuntimeException e) {
                o = new JsonObject();
            }
        }
        o.addProperty(idSalida, huella);
        escribirAtomico(p, o.toString());
    }

    /** {@code actualizadoEn} del último plan bajado del Panel para ese ciclo; 0 si nunca se bajó. */
    public long planBajado(long cicloId) {
        JsonObject o = leerPreferencias();
        try {
            return o.has("planesBajados") ? o.getAsJsonObject("planesBajados").get(String.valueOf(cicloId)).getAsLong()
                    : 0;
        } catch (RuntimeException e) {
            return 0;
        }
    }

    public synchronized void planBajado(long cicloId, long actualizadoEn) throws IOException {
        JsonObject o = leerPreferencias();
        JsonObject bajados = o.has("planesBajados") && o.get("planesBajados").isJsonObject()
                ? o.getAsJsonObject("planesBajados") : new JsonObject();
        bajados.addProperty(String.valueOf(cicloId), actualizadoEn);
        o.add("planesBajados", bajados);
        guardarPreferencias(o);
    }

    private static String texto(JsonObject o, String clave) {
        try {
            return o.has(clave) && !o.get(clave).isJsonNull() ? o.get(clave).getAsString() : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static List<String> lista(JsonObject o, String clave) {
        List<String> res = new ArrayList<>();
        try {
            if (o.has(clave)) for (JsonElement e : o.getAsJsonArray(clave)) res.add(e.getAsString());
        } catch (RuntimeException e) {
            // dañada: se la trata como vacía
        }
        return res;
    }
}
