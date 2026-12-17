package com.running.service.datos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.model.Corredor;
import com.running.model.PerfilVelocidad;
import com.running.service.ritmos.RitmosPrueba;
import static org.junit.jupiter.api.Assertions.assertNull;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CorredorRepoTest {

    @Test
    void vacioAlPrincipio(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            Corredor c = new CorredorRepo(db, 1).cargar();
            assertEquals(0, c.fcu());
            assertNull(c.ritmos());
            assertEquals(PerfilVelocidad.SPEEDSTER, c.perfil());
            assertTrue(c.marcasManual().isEmpty());
        }
    }

    @Test
    void idaYVuelta(@TempDir Path dir) throws Exception {
        Corredor c = new Corredor(172, RitmosPrueba.ejemplo(), PerfilVelocidad.ENDURANCE_MONSTER, Map.of(5.0, 1500, 21.1, 340));
        try (Database db = DatosPrueba.abrir(dir)) {
            new CorredorRepo(db, 1).guardar(c);
        }
        try (Database db = DatosPrueba.abrir(dir)) {
            CorredorRepo repo = new CorredorRepo(db, 1);
            assertEquals(c, repo.cargar());
            // Guardar de nuevo reemplaza las marcas en vez de acumularlas
            Corredor otro = new Corredor(0, null, PerfilVelocidad.SPEEDSTER, Map.of(10.0, 3000));
            repo.guardar(otro);
            assertEquals(otro, repo.cargar());
        }
    }
}
