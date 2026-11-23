package com.running.service.ritmos;

import com.running.model.RitmosMcMillan;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.time.LocalDate;

/** Los ritmos del PDF de ejemplo (5K en 29:41), para los tests de todo el proyecto. */
public final class RitmosPrueba {

    private RitmosPrueba() {}

    public static Path pdfEjemplo() {
        try {
            return Path.of(RitmosPrueba.class.getResource("/mcmillan/ejemplo.pdf").toURI());
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    public static RitmosMcMillan ejemplo() {
        return LectorMcMillan.leer(pdfEjemplo(), LocalDate.of(2026, 11, 23));
    }
}
