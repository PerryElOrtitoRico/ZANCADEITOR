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
        return GeneradorPlan.generar(1, new Parametros(d, HOY.plusWeeks(15).plusDays(6), 2, dias, 170, HOY),
                Tablas.originales(), null);
    }

    @Test
    void generaPdfNoVacio(@TempDir Path dir) throws Exception {
        Path destino = dir.resolve("plan.pdf");
        PlanPdf.exportar(plan(Distancia.K10, 5), Zonas.desdeFcu(170), destino);

        byte[] bytes = Files.readAllBytes(destino);
        assertEquals("%PDF", new String(bytes, 0, 4, java.nio.charset.StandardCharsets.ISO_8859_1));
        assertTrue(bytes.length > 1024, "pesa " + bytes.length);
    }

    @Test
    void generaPdfConRitmosYTodasLasDistanciasYDias(@TempDir Path dir) throws Exception {
        var zonas = Zonas.desdeCorredor(new Corredor(170, Map.of(1, 400, 2, 360, 3, 300), Map.of()));
        for (Distancia d : Distancia.values()) {
            for (int dias : new int[]{2, 7}) {
                Path destino = dir.resolve(d + "-" + dias + ".pdf");
                PlanPdf.exportar(plan(d, dias), zonas, destino);
                assertTrue(Files.size(destino) > 1024, d + " " + dias);
            }
        }
    }

    @Test
    void carpetaInexistente_esUnErrorLegible(@TempDir Path dir) {
        IllegalArgumentException e = org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> PlanPdf.exportar(plan(Distancia.K5, 3), Zonas.desdeFcu(170), dir.resolve("no").resolve("p.pdf")));
        assertTrue(e.getMessage().startsWith("No se pudo guardar"));
    }
}
