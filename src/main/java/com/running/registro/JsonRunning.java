package com.running.registro;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.util.List;

/** Lee y escribe los archivos {@code running-plan} y {@code running-registro} (JSON; plan versión 2, registro versión 1). */
public final class JsonRunning {

    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().setPrettyPrinting().create();

    private static final String DANADO = "El archivo está dañado: algún campo tiene un tipo o un valor que no corresponde.";

    private JsonRunning() {}

    public static PlanArchivo planDeJson(String json) {
        JsonObject raiz = validar(json, PlanArchivo.FORMATO, PlanArchivo.VERSION, "un plan");
        if (raiz.get("version").getAsInt() < PlanArchivo.VERSION) {
            throw new IllegalArgumentException("Este plan es de una versión vieja de ZANCADEITOR: generalo de nuevo en la PC.");
        }
        PlanArchivo p;
        try {
            p = GSON.fromJson(raiz, PlanArchivo.class);
        } catch (JsonParseException e) {
            throw new IllegalArgumentException(DANADO, e);
        }
        return new PlanArchivo(p.formato(), p.version(), p.cicloId(), p.titulo(),
                p.semanas() == null ? List.of() : p.semanas(), p.zonasFc() == null ? List.of() : p.zonasFc(),
                p.sesiones() == null ? List.of() : p.sesiones());
    }

    public static String aJson(PlanArchivo plan) {
        return GSON.toJson(plan);
    }

    public static RegistroArchivo registroDeJson(String json) {
        JsonObject raiz = validar(json, RegistroArchivo.FORMATO, RegistroArchivo.VERSION, "un registro");
        RegistroArchivo r;
        try {
            r = GSON.fromJson(raiz, RegistroArchivo.class);
        } catch (JsonParseException e) {
            throw new IllegalArgumentException(DANADO, e);
        }
        return new RegistroArchivo(r.formato(), r.version(), r.salidas() == null ? List.of() : r.salidas(),
                r.anotaciones() == null ? List.of() : r.anotaciones(), r.cicloId(), r.exportado());
    }

    public static String aJson(RegistroArchivo registro) {
        return GSON.toJson(registro);
    }

    private static JsonObject validar(String json, String formato, int versionMaxima, String que) {
        String ajeno = "El archivo no es " + que + " de ZANCADEITOR.";
        JsonElement elemento;
        try {
            elemento = JsonParser.parseString(json == null ? "" : json);
        } catch (JsonParseException e) {
            throw new IllegalArgumentException(ajeno, e);
        }
        if (!elemento.isJsonObject()) {
            throw new IllegalArgumentException(ajeno);
        }
        JsonObject raiz = elemento.getAsJsonObject();
        JsonElement f = raiz.get("formato");
        if (f == null || !f.isJsonPrimitive() || !formato.equals(f.getAsString())) {
            throw new IllegalArgumentException(ajeno);
        }
        int version;
        try {
            version = raiz.get("version").getAsInt();
        } catch (RuntimeException e) {
            throw new IllegalArgumentException(DANADO, e);
        }
        if (version <= 0) {
            throw new IllegalArgumentException(DANADO);
        }
        if (version > versionMaxima) {
            throw new IllegalArgumentException("El archivo es de una versión más nueva (" + version
                    + ") que la que entiende este programa (" + versionMaxima + "). Actualizá ZANCADEITOR.");
        }
        return raiz;
    }
}
