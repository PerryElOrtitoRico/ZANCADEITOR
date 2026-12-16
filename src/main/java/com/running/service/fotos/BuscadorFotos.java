package com.running.service.fotos;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Busca fotos de zapatillas por marca y modelo.
 *
 * <p>Fuente: página HTML de resultados de Bing Imágenes (sin clave ni API paga). Cada resultado
 * trae en el atributo {@code m} un JSON con {@code murl}, la URL de la imagen original (casi
 * siempre la foto de producto de la tienda o de la marca).
 *
 * <p>Riesgo: no es una API oficial. Bing puede cambiar el formato del HTML (entonces
 * {@link #extraer} devuelve vacío y la búsqueda falla en silencio) o bloquear pedidos
 * automáticos. Los tests usan una respuesta guardada, así que no avisan de ese cambio.
 */
public class BuscadorFotos {

    private static final int MAX = 8;
    private static final Pattern MURL = Pattern.compile("murl&quot;:&quot;(https://.+?)&quot;");
    private static final String AGENTE = "Mozilla/5.0 (X11; Linux x86_64) Gecko/20100101 Firefox/120.0";

    private final Function<URI, Optional<String>> traer;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NORMAL).build();

    public BuscadorFotos(Function<URI, Optional<String>> traer) {
        this.traer = traer;
    }

    public BuscadorFotos() {
        this.traer = uri -> pedir(uri, HttpResponse.BodyHandlers.ofString());
    }

    /** Hasta 8 URLs de imagen; lista vacía ante cualquier falla. */
    public List<URI> buscar(String marca, String modelo) {
        try {
            String q = URLEncoder.encode(marca + " " + modelo + " zapatillas", StandardCharsets.UTF_8);
            return traer.apply(URI.create("https://www.bing.com/images/search?q=" + q))
                    .map(BuscadorFotos::extraer).orElse(List.of());
        } catch (RuntimeException e) {
            return List.of();
        }
    }

    public Optional<byte[]> bajar(URI imagen) {
        if (imagen == null || !"https".equals(imagen.getScheme())) return Optional.empty();
        try {
            HttpRequest req = HttpRequest.newBuilder(imagen).timeout(Duration.ofSeconds(8))
                    .header("User-Agent", AGENTE).build();
            HttpResponse<java.io.InputStream> r = http.send(req, HttpResponse.BodyHandlers.ofInputStream());
            try (var in = r.body()) {
                return r.statusCode() == 200 ? leerImagen(r.headers().firstValue("Content-Type").orElse(""), in) : Optional.empty();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    static final int MAX_BYTES = 5 * 1024 * 1024;

    /** Devuelve los bytes solo si el tipo es image/* y no pasa de 5 MB. */
    static Optional<byte[]> leerImagen(String contentType, java.io.InputStream in) throws java.io.IOException {
        if (contentType == null || !contentType.toLowerCase().startsWith("image/")) return Optional.empty();
        byte[] datos = in.readNBytes(MAX_BYTES + 1);
        return datos.length > MAX_BYTES ? Optional.empty() : Optional.of(datos);
    }

    /** Saca las URLs https de imagen del HTML de resultados, sin repetidas. */
    static List<URI> extraer(String html) {
        List<URI> urls = new ArrayList<>();
        Matcher m = MURL.matcher(html);
        while (m.find() && urls.size() < MAX) {
            try {
                URI u = URI.create(m.group(1).replace("&amp;", "&"));
                if (!urls.contains(u)) urls.add(u);
            } catch (IllegalArgumentException e) {
                // URL mal formada: se descarta esa y se sigue
            }
        }
        return urls;
    }

    private <T> Optional<T> pedir(URI uri, HttpResponse.BodyHandler<T> cuerpo) {
        try {
            HttpRequest req = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(8))
                    .header("User-Agent", AGENTE).build();
            HttpResponse<T> r = http.send(req, cuerpo);
            return r.statusCode() == 200 ? Optional.of(r.body()) : Optional.empty();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } catch (Exception e) {
            return Optional.empty();
        }
    }
}
