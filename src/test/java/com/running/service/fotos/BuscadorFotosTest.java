package com.running.service.fotos;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class BuscadorFotosTest {

    @Test
    void extraeUrlsDeUnaRespuestaGuardada() throws IOException {
        String html;
        try (var in = getClass().getResourceAsStream("/fotos/bing-falcon5.html")) {
            html = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        List<URI> urls = BuscadorFotos.extraer(html);
        assertTrue(urls.size() >= 3, "urls: " + urls);
        urls.forEach(u -> assertEquals("https", u.getScheme()));
    }

    @Test
    void buscadorDevuelveVacioSiFalla() {
        assertEquals(List.of(), new BuscadorFotos(u -> Optional.empty()).buscar("Adidas", "Falcon 5"));
        assertEquals(List.of(), new BuscadorFotos(u -> { throw new RuntimeException("x"); }).buscar("Adidas", "Falcon 5"));
        assertEquals(List.of(), new BuscadorFotos(u -> Optional.of("<html>basura</html>")).buscar("Adidas", "Falcon 5"));
    }

    @Test
    void leerImagenValidaTipoYTamano() throws IOException {
        var chico = new java.io.ByteArrayInputStream(new byte[]{1, 2, 3});
        assertArrayEquals(new byte[]{1, 2, 3}, BuscadorFotos.leerImagen("image/jpeg", chico).get());
        assertTrue(BuscadorFotos.leerImagen("text/html", new java.io.ByteArrayInputStream(new byte[]{1})).isEmpty());
        var grande = new java.io.ByteArrayInputStream(new byte[BuscadorFotos.MAX_BYTES + 1]);
        assertTrue(BuscadorFotos.leerImagen("image/png", grande).isEmpty());
    }

    @Test
    void bajarRechazaHttp() {
        assertTrue(new BuscadorFotos(u -> Optional.empty()).bajar(URI.create("http://x.com/a.jpg")).isEmpty());
    }

    @Test
    void extraeUrlConAmpersand() {
        List<URI> u = BuscadorFotos.extraer("murl&quot;:&quot;https://a.com/i.jpg?x=1&amp;y=2&quot;,");
        assertEquals(List.of(URI.create("https://a.com/i.jpg?x=1&y=2")), u);
    }

    @Test
    void extraeMaximo8SinRepetidas() {
        StringBuilder sb = new StringBuilder("murl&quot;:&quot;https://a.com/0.jpg&quot;murl&quot;:&quot;https://a.com/0.jpg&quot;");
        for (int i = 1; i < 12; i++) sb.append("murl&quot;:&quot;https://a.com/" + i + ".jpg&quot;");
        List<URI> u = BuscadorFotos.extraer(sb.toString());
        assertEquals(8, u.size());
        assertEquals(8, u.stream().distinct().count());
    }
}
