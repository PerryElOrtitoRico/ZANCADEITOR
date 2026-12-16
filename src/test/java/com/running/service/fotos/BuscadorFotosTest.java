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
}
