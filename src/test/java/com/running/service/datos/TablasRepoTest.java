package com.running.service.datos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.running.service.calculo.Tablas;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TablasRepoTest {

    @Test
    void sinGuardarDevuelveLasOriginales(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            assertEquals(Tablas.originales(), new TablasRepo(db).cargar());
        }
    }

    @Test
    void tablas_restaurar(@TempDir Path dir) throws Exception {
        Tablas o = Tablas.originales();
        Tablas editadas = new Tablas(o.multiplicadores(), new com.running.service.calculo.ReglaLarga(0.25, 0.3,
                o.larga().topeKm(), o.larga().topeMinutos(), o.larga().diasMinimosAntesCarrera()), o.balance(), o.calidad(),
                o.ritmoZona(), o.menu());
        try (Database db = DatosPrueba.abrir(dir)) {
            TablasRepo repo = new TablasRepo(db);
            repo.guardar(editadas);
            assertEquals(editadas, repo.cargar());
            assertNotEquals(o, repo.cargar());
            assertEquals(o, repo.restaurar());
            assertEquals(o, repo.cargar());
        }
        // Las ediciones sobreviven al cerrar y volver a abrir
        try (Database db = DatosPrueba.abrir(dir)) {
            new TablasRepo(db).guardar(editadas);
        }
        try (Database db = DatosPrueba.abrir(dir)) {
            assertEquals(editadas, new TablasRepo(db).cargar());
        }
    }
}
