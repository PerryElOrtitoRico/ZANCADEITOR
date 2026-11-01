package com.running.registro;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

/** Lee y escribe los archivos {@code running-plan} y {@code running-registro} (JSON, versión 1). */
public final class JsonRunning {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private JsonRunning() {}

    public static PlanArchivo planDeJson(String json) {
        JsonObject raiz = validar(json, PlanArchivo.FORMATO, PlanArchivo.VERSION, "un plan");
        return GSON.fromJson(raiz, PlanArchivo.class);
    }

    public static String aJson(PlanArchivo plan) {
        return GSON.toJson(plan);
    }

    public static RegistroArchivo registroDeJson(String json) {
        JsonObject raiz = validar(json, RegistroArchivo.FORMATO, RegistroArchivo.VERSION, "un registro");
        return GSON.fromJson(raiz, RegistroArchivo.class);
    }

    public static String aJson(RegistroArchivo registro) {
        return GSON.toJson(registro);
    }

    private static JsonObject validar(String json, String formato, int versionMaxima, String que) {
        String ajeno = "El archivo no es " + que + " de RUNNING.";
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
            throw new IllegalArgumentException(ajeno, e);
        }
        if (version > versionMaxima) {
            throw new IllegalArgumentException("El archivo es de una versión más nueva (" + version
                    + ") que la que entiende este programa (" + versionMaxima + "). Actualizá RUNNING.");
        }
        return raiz;
    }
}
