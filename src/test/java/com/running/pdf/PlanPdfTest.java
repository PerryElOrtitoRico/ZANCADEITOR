package com.running.pdf;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.model.Corredor;
import com.running.model.Distancia;
import com.running.model.Parametros;
import com.running.model.PlanGenerado;
import com.running.model.Zonas;
import com.running.service.calculo.GeneradorPlan;
import com.running.service.calculo.Tablas;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlanPdfTest {

    private static final LocalDate HOY = LocalDate.of(2026, 11, 2);

    private static PlanGenerado plan(Distancia d, int dias) {
        return GeneradorPlan.generar(1, new Parametros(d, HOY.plusWeeks(5).plusDays(6), 2, dias, HOY,
                java.util.List.of(new com.running.model.BloquePrograma(com.running.model.Fase.BASE, 3),
                        new com.running.model.BloquePrograma(com.running.model.Fase.PICO, 2),
                        new com.running.model.BloquePrograma(com.running.model.Fase.TAPER, 1))),
                Tablas.originales(), com.running.service.ritmos.RitmosPrueba.ejemplo(),
                com.running.model.PerfilVelocidad.SPEEDSTER);
    }

    @Test
    void generaPdfNoVacio(@TempDir Path dir) throws Exception {
        Path destino = dir.resolve("plan.pdf");
        PlanPdf.exportar(plan(Distancia.K10, 5), com.running.service.ritmos.RitmosPrueba.ejemplo(), com.running.model.PerfilVelocidad.SPEEDSTER, Zonas.desdeFcu(170), destino);

        byte[] bytes = Files.readAllBytes(destino);
        assertEquals("%PDF", new String(bytes, 0, 4, java.nio.charset.StandardCharsets.ISO_8859_1));
        assertTrue(bytes.length > 1024, "pesa " + bytes.length);
    }

    @Test
    void generaPdfConRitmosYTodasLasDistanciasYDias(@TempDir Path dir) throws Exception {
        var zonas = Zonas.desdeFcu(170);
        for (Distancia d : Distancia.values()) {
            for (int dias : new int[]{2, 7}) {
                Path destino = dir.resolve(d + "-" + dias + ".pdf");
                PlanPdf.exportar(plan(d, dias), com.running.service.ritmos.RitmosPrueba.ejemplo(), com.running.model.PerfilVelocidad.SPEEDSTER, zonas, destino);
                assertTrue(Files.size(destino) > 1024, d + " " + dias);
            }
        }
    }

    @Test
    void carpetaInexistente_esUnErrorLegible(@TempDir Path dir) {
        IllegalArgumentException e = org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> PlanPdf.exportar(plan(Distancia.K5, 3), com.running.service.ritmos.RitmosPrueba.ejemplo(), com.running.model.PerfilVelocidad.SPEEDSTER, java.util.List.of(), dir.resolve("no").resolve("p.pdf")));
        assertTrue(e.getMessage().startsWith("No se pudo guardar"));
    }

    @Test
    void muestraDiasYRitmosSinDiasDeLaSemana(@TempDir Path dir) throws Exception {
        Path destino = dir.resolve("plan.pdf");
        PlanPdf.exportar(plan(Distancia.K5, 3), com.running.service.ritmos.RitmosPrueba.ejemplo(), com.running.model.PerfilVelocidad.SPEEDSTER, java.util.List.of(), destino);
        com.lowagie.text.pdf.PdfReader r = new com.lowagie.text.pdf.PdfReader(destino.toString());
        StringBuilder texto = new StringBuilder();
        com.lowagie.text.pdf.parser.PdfTextExtractor x = new com.lowagie.text.pdf.parser.PdfTextExtractor(r);
        for (int i = 1; i <= r.getNumberOfPages(); i++) texto.append(x.getTextFromPage(i));
        r.close();
        assertTrue(texto.toString().contains("Día 1"), texto.toString());
        assertTrue(texto.toString().contains("7:18–7:51"), texto.toString());
        assertTrue(!texto.toString().contains("Lunes"), texto.toString());
    }
}
