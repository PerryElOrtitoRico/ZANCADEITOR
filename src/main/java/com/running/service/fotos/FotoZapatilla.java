package com.running.service.fotos;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

/** Lee la foto elegida para una zapatilla y la guarda como JPEG. */
public final class FotoZapatilla {

    static final int MAX_LADO = 6000;

    private FotoZapatilla() {}

    /** Decodifica la imagen; mira el tamaño antes de decodificar para no llenar la memoria con una enorme. */
    public static BufferedImage leer(byte[] datos) throws IOException {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(datos))) {
            Iterator<ImageReader> lectores = in == null ? null : ImageIO.getImageReaders(in);
            if (lectores == null || !lectores.hasNext()) throw new IOException("No se pudo leer la imagen.");
            ImageReader r = lectores.next();
            int ancho;
            int alto;
            BufferedImage img;
            try {
                r.setInput(in);
                ancho = r.getWidth(0);
                alto = r.getHeight(0);
                img = ancho > MAX_LADO || alto > MAX_LADO ? null : r.read(0);
            } catch (IOException | RuntimeException e) {
                throw new IOException("No se pudo leer la imagen.", e);
            } finally {
                r.dispose();
            }
            if (ancho > MAX_LADO || alto > MAX_LADO) {
                throw new IOException("La imagen es demasiado grande (más de " + MAX_LADO + " px de lado).");
            }
            if (img == null) throw new IOException("No se pudo leer la imagen.");
            return img;
        }
    }

    /** Guarda como JPEG (fondo blanco donde había transparencia) en un temporal y lo mueve encima de {@code destino}. */
    public static void guardar(BufferedImage img, Path destino) throws IOException {
        Files.createDirectories(destino.getParent());
        BufferedImage rgb = new BufferedImage(img.getWidth(), img.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        g.drawImage(img, 0, 0, Color.WHITE, null);
        g.dispose();
        Path tmp = Files.createTempFile(destino.getParent(), "foto", ".tmp");
        try {
            if (!ImageIO.write(rgb, "jpg", tmp.toFile())) throw new IOException("No se pudo guardar la foto como JPEG.");
            Files.move(tmp, destino, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }
}
