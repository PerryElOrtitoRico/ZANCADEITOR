package com.running.service.calculo;

import static com.running.model.PerfilVelocidad.SPEEDSTER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.running.model.BloquePrograma;
import com.running.model.Distancia;
import com.running.model.Fase;
import com.running.model.Parametros;
import com.running.model.PlanGenerado;
import com.running.model.Zapatilla;
import com.running.registro.PlanArchivo;
import com.running.registro.UsoZapatilla;
import com.running.registro.ZapatillaPlan;
import com.running.service.ritmos.RitmosPrueba;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ArmadorCalzadoTest {

    private static Zapatilla zapa(String id) {
        return new Zapatilla(id, "Nike", "Pegasus", List.of(UsoZapatilla.values()[0]), 700, 50);
    }

    @Test
    void armaConBaseYSinFoto(@TempDir Path dir) {
        List<ZapatillaPlan> r = ArmadorCalzado.armar(List.of(zapa("z1")), Map.of("z1", 123.5), dir);
        assertEquals(1, r.size());
        assertEquals(123.5, r.get(0).kmBase(), 1e-9);
        assertEquals(700, r.get(0).kmMaximos(), 1e-9);
        assertNull(r.get(0).fotoJpegBase64());
    }

    @Test
    void fotoSeAchica(@TempDir Path dir) throws Exception {
        ImageIO.write(new BufferedImage(1000, 800, BufferedImage.TYPE_INT_RGB), "jpg", dir.resolve("z1.jpg").toFile());
        String b64 = ArmadorCalzado.armar(List.of(zapa("z1")), Map.of(), dir).get(0).fotoJpegBase64();
        assertNotNull(b64);
        BufferedImage img = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(b64)));
        assertEquals(256, img.getWidth());
    }

    @Test
    void fotoIlegibleEsNull(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("z1.jpg"), "no soy una imagen");
        assertNull(ArmadorCalzado.armar(List.of(zapa("z1")), Map.of(), dir).get(0).fotoJpegBase64());
    }

    @Test
    void planLlevaSalidasContadas() {
        PlanGenerado plan = GeneradorPlan.generar(7, new Parametros(Distancia.K5, 3, 3, LocalDate.of(2026, 11, 30),
                List.of(new BloquePrograma(Fase.BASE, 3))), Tablas.originales(), RitmosPrueba.ejemplo(), SPEEDSTER);
        PlanArchivo a = ArmadorPlan.armar(7, plan, List.of(), List.of(), List.of("a", "b"));
        assertEquals(List.of("a", "b"), a.salidasContadas());
    }
}
