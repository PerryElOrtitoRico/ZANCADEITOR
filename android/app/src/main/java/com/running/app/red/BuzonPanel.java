package com.running.app.red;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.running.app.datos.Buzon;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * El buzón de archivos del Panel por HTTP ({@code /api/archivos}). Timeouts de 10 s, sin seguir redirecciones, y el
 * token nunca se registra ni se muestra. Llamar fuera del hilo de la UI.
 */
public final class BuzonPanel implements Buzon {

    private static final int TIMEOUT_MS = 10_000;

    private final String url;
    private final String token;

    /** @param url la dirección del Panel, por ejemplo {@code http://server-franco:8080} (con o sin barra final) */
    public BuzonPanel(String url, String token) {
        this.url = url.strip().replaceAll("/+$", "");
        this.token = token.strip();
    }

    @Override
    public boolean subir(String nombre, String json) {
        try {
            return pedir("PUT", "/api/archivos/" + codificar(nombre), json).estado / 100 == 2;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    @Override
    public boolean publicar(String json) {
        try {
            return pedir("POST", "/api/registros", json, "application/json; charset=utf-8").estado / 100 == 2;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    @Override
    public String bajar(String nombre) {
        try {
            Respuesta r = pedir("GET", "/api/archivos/" + codificar(nombre), null);
            if (r.estado / 100 != 2) return null;
            JsonElement contenido = JsonParser.parseString(r.cuerpo).getAsJsonObject().get("contenido");
            return contenido == null || contenido.isJsonNull() ? null : contenido.getAsString();
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    @Override
    public List<String[]> listar(String prefijo) {
        List<String[]> res = new ArrayList<>();
        try {
            Respuesta r = pedir("GET", "/api/archivos?prefijo=" + codificar(prefijo), null);
            if (r.estado / 100 != 2) return res;
            JsonArray lista = JsonParser.parseString(r.cuerpo).getAsJsonArray();
            for (JsonElement e : lista) {
                JsonObject o = e.getAsJsonObject();
                res.add(new String[]{o.get("nombre").getAsString(), String.valueOf(o.get("actualizadoEn").getAsLong())});
            }
        } catch (IOException | RuntimeException e) {
            res.clear();
        }
        return res;
    }

    /** GET {@code /api/dia/<fecha>}: lo que usa «Probar»; devuelve el código HTTP. */
    public int probar(String fecha) throws IOException {
        return pedir("GET", "/api/dia/" + codificar(fecha), null).estado;
    }

    private static String codificar(String texto) throws IOException {
        return URLEncoder.encode(texto, "UTF-8");
    }

    private record Respuesta(int estado, String cuerpo) {}

    private Respuesta pedir(String metodo, String ruta, String cuerpo) throws IOException {
        return pedir(metodo, ruta, cuerpo, "text/plain; charset=utf-8");
    }

    private Respuesta pedir(String metodo, String ruta, String cuerpo, String tipoCuerpo) throws IOException {
        HttpURLConnection con = (HttpURLConnection) new URL(url + ruta).openConnection();
        try {
            con.setRequestMethod(metodo);
            con.setConnectTimeout(TIMEOUT_MS);
            con.setReadTimeout(TIMEOUT_MS);
            con.setInstanceFollowRedirects(false);
            try {
                con.setRequestProperty("Authorization", "Bearer " + token);
            } catch (IllegalArgumentException e) {
                throw new IOException("El token tiene caracteres que no se pueden mandar.");
            }
            con.setRequestProperty("Accept", "application/json");
            if (cuerpo != null) {
                con.setDoOutput(true);
                con.setRequestProperty("Content-Type", tipoCuerpo);
                try (OutputStream salida = con.getOutputStream()) {
                    salida.write(cuerpo.getBytes(StandardCharsets.UTF_8));
                }
            }
            int estado = con.getResponseCode();
            return new Respuesta(estado, leer(estado >= 400 ? con.getErrorStream() : con.getInputStream()));
        } finally {
            con.disconnect();
        }
    }

    private static String leer(InputStream entrada) throws IOException {
        if (entrada == null) return "";
        try (InputStream i = entrada) {
            ByteArrayOutputStream salida = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int n;
            while ((n = i.read(buffer)) > 0) salida.write(buffer, 0, n);
            return new String(salida.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
