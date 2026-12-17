package com.running.service.datos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.running.model.Zapatilla;
import com.running.registro.SalidaRegistro;
import com.running.registro.UsoZapatilla;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ZapatillaRepoTest {

    private static SalidaRegistro salida(String id, int metros, String zapatilla) {
        return new SalidaRegistro(id, null, "2026-12-01T08:00:00", 3000, metros, null, null, null, null, null,
                "celular", null, null, null, zapatilla);
    }

    private static Zapatilla zapa(double previos) {
        return new Zapatilla(null, "Nike", "Pegasus", List.of(UsoZapatilla.BASE, UsoZapatilla.UMBRAL), 700, previos);
    }

    @Test
    void guardaYListaConUsos(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            ZapatillaRepo repo = new ZapatillaRepo(db, 1);
            Zapatilla g = repo.guardar(zapa(0));
            assertEquals(List.of(g), repo.listar());
            assertEquals(List.of(UsoZapatilla.BASE, UsoZapatilla.UMBRAL), repo.listar().get(0).usos());
            assertEquals(dir.resolve("zapatillas"), repo.carpetaFotos());
            assertEquals(java.util.Map.of(g.id(), "Nike Pegasus"), repo.nombres());
        }
    }

    @Test
    void kmHechosConPreviosYSalidas(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            ZapatillaRepo repo = new ZapatillaRepo(db, 1);
            Zapatilla g = repo.guardar(zapa(120));
            new RegistroRepo(db, 1).importar(DatosPrueba.registro(salida("a", 10000, g.id()), salida("b", 8000, g.id())));
            assertEquals(138.0, repo.kmHechos().get(g.id()), 1e-9);
            assertEquals(List.of("a", "b"), repo.idsContados());
        }
    }

    @Test
    void repoIgnoraIdsDesconocidos(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            ZapatillaRepo repo = new ZapatillaRepo(db, 1);
            new RegistroRepo(db, 1).importar(DatosPrueba.registro(salida("a", 10000, "no-existe")));
            assertEquals(java.util.Map.of(), repo.kmHechos());
        }
    }

    @Test
    void borrarDejaLasSalidas(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            ZapatillaRepo repo = new ZapatillaRepo(db, 1);
            Zapatilla g = repo.guardar(zapa(0));
            new RegistroRepo(db, 1).importar(DatosPrueba.registro(salida("a", 5000, g.id())));
            repo.borrar(g.id());
            assertEquals(List.of(), repo.listar());
            assertEquals(List.of(), repo.idsContados()); // la zapatilla ya no existe: no se suma ni se lista
        }
    }

    @Test
    void idsContadosSonLosQueSumaKmHechosDeCualquierCiclo(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            ZapatillaRepo repo = new ZapatillaRepo(db, 1);
            Zapatilla g = repo.guardar(zapa(0));
            RegistroRepo registro = new RegistroRepo(db, 1);
            registro.importar(DatosPrueba.registro(salida("a", 10000, g.id()), salida("b", 4000, null)));
            try (var st = db.conexion().createStatement()) {
                st.executeUpdate("UPDATE salida_hecha SET ciclo_id = 99 WHERE id = 'a'"); // guardada en otro ciclo
            }
            assertEquals(List.of("a"), repo.idsContados());
            assertEquals(10.0, repo.kmHechos().get(g.id()), 1e-9);
        }
    }

    @Test
    void rechazaDatosInvalidos(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            ZapatillaRepo repo = new ZapatillaRepo(db, 1);
            assertThrows(IllegalArgumentException.class, () -> repo.guardar(new Zapatilla(null, "N", "M", List.of(), 5, 0)));
            List<UsoZapatilla> u = List.of(UsoZapatilla.BASE);
            assertThrows(IllegalArgumentException.class, () -> repo.guardar(new Zapatilla(null, "N", "M", u, 0, 0)));
            assertThrows(IllegalArgumentException.class, () -> repo.guardar(new Zapatilla(null, "N", "M", u, 5, -1)));
            assertThrows(IllegalArgumentException.class, () -> repo.guardar(new Zapatilla(null, " ", "M", u, 5, 0)));
            assertThrows(IllegalArgumentException.class, () -> repo.guardar(new Zapatilla(null, "N", "", u, 5, 0)));
        }
    }

    @Test
    void ordenParaTarjetasActivasMasGastadasPrimeroYJubiladasAlFinal() {
        Zapatilla nueva = new Zapatilla("a", "A", "1", List.of(), 500, 0);
        Zapatilla gastada = new Zapatilla("b", "B", "2", List.of(), 500, 0);
        Zapatilla jubilada = new Zapatilla("c", "C", "3", List.of(), 500, 0);
        Zapatilla muyJubilada = new Zapatilla("d", "D", "4", List.of(), 100, 0);
        Zapatilla sinKm = new Zapatilla("e", "E", "5", List.of(), 500, 200); // no está en el mapa: cuentan los previos
        var km = java.util.Map.of("a", 10.0, "b", 391.0, "c", 500.0, "d", 900.0);
        assertEquals(List.of(gastada, sinKm, nueva, muyJubilada, jubilada),
                ZapatillaRepo.ordenarParaTarjetas(List.of(nueva, jubilada, sinKm, muyJubilada, gastada), km));
    }

    @Test
    void ordenParaTarjetasPorDesgasteYNoPorKm() {
        Zapatilla corta = new Zapatilla("a", "A", "1", List.of(), 250, 0);   // 200/250 = 80 %
        Zapatilla larga = new Zapatilla("b", "B", "2", List.of(), 1000, 0);  // 300/1000 = 30 %
        Zapatilla empate = new Zapatilla("c", "C", "3", List.of(), 500, 0);  // 150/500 = 30 %, menos km que larga
        var km = java.util.Map.of("a", 200.0, "b", 300.0, "c", 150.0);
        assertEquals(List.of(corta, larga, empate),
                ZapatillaRepo.ordenarParaTarjetas(List.of(empate, larga, corta), km));
    }
}
