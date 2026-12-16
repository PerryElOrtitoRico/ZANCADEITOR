package com.running.service.calculo;

import com.running.model.Zapatilla;
import com.running.registro.ZapatillaPlan;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;

/** Arma el calzado que viaja en el plan al celular: km ya hechos y foto chica en base64. */
public final class ArmadorCalzado {

    private static final int ANCHO_FOTO = 256;

    private ArmadorCalzado() {}

    public static List<ZapatillaPlan> armar(List<Zapatilla> zs, Map<String, Double> kmHechos, Path carpetaFotos) {
        List<ZapatillaPlan> r = new ArrayList<>();
        for (Zapatilla z : zs) {
            r.add(new ZapatillaPlan(z.id(), z.marca(), z.modelo(), z.usos(), z.kmMaximos(),
                    kmHechos.getOrDefault(z.id(), 0.0), foto(carpetaFotos.resolve(z.id() + ".jpg"))));
        }
        return List.copyOf(r);
    }

    /** JPEG de 256 px de ancho en base64; null si no está o no se puede leer (una foto mala no frena el plan). */
    private static String foto(Path archivo) {
        try {
            if (!Files.isRegularFile(archivo)) return null;
            BufferedImage original = ImageIO.read(archivo.toFile());
            if (original == null) return null;
            int alto = Math.max(1, Math.round(original.getHeight() * (float) ANCHO_FOTO / original.getWidth()));
            BufferedImage chica = new BufferedImage(ANCHO_FOTO, alto, BufferedImage.TYPE_INT_RGB);
            var g = chica.createGraphics();
            g.drawImage(original.getScaledInstance(ANCHO_FOTO, alto, Image.SCALE_SMOOTH), 0, 0, null);
            g.dispose();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            if (!ImageIO.write(chica, "jpg", out)) return null;
            return Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (Exception e) {
            return null;
        }
    }
}
