package com.running.service.fotos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FotoZapatillaTest {

    private static byte[] png(int ancho, int alto) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_ARGB), "png", out);
        return out.toByteArray();
    }

    @Test
    void leeYGuardaComoJpegConTransparencia(@TempDir Path dir) throws Exception {
        Path destino = dir.resolve("zapatillas").resolve("x.jpg");
        FotoZapatilla.guardar(FotoZapatilla.leer(png(40, 30)), destino);
        BufferedImage guardada = ImageIO.read(destino.toFile());
        assertEquals(40, guardada.getWidth());
        try (var archivos = Files.list(destino.getParent())) {
            assertEquals(1, archivos.count()); // no queda el temporal
        }
    }

    @Test
    void rechazaBytesQueNoSonImagen() {
        IOException e = assertThrows(IOException.class, () -> FotoZapatilla.leer("<html>".getBytes()));
        assertEquals("No se pudo leer la imagen.", e.getMessage());
    }

    @Test
    void rechazaImagenesDeMasDe6000Px() throws Exception {
        byte[] enorme = png(FotoZapatilla.MAX_LADO + 1, 1);
        IOException e = assertThrows(IOException.class, () -> FotoZapatilla.leer(enorme));
        assertEquals("La imagen es demasiado grande (más de 6000 px de lado).", e.getMessage());
    }

    @Test
    void guardaAchicadaA600PxDeLadoMayor(@TempDir Path dir) throws Exception {
        Path destino = dir.resolve("x.jpg");
        FotoZapatilla.guardar(new BufferedImage(2000, 1000, BufferedImage.TYPE_INT_RGB), destino);
        BufferedImage guardada = ImageIO.read(destino.toFile());
        assertEquals(600, guardada.getWidth());
        assertEquals(300, guardada.getHeight());
    }
}
