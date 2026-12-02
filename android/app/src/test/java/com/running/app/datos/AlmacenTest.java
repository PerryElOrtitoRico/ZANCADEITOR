package com.running.app.datos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.registro.JsonRunning;
import com.running.registro.PlanArchivo;
import com.running.registro.RegistroArchivo;
import com.running.registro.SalidaRegistro;
import com.running.registro.SesionPlan;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AlmacenTest {

    @TempDir
    Path dir;

    private static String ejemplo(String nombre) throws IOException {
        return new String(Files.readAllBytes(Paths.get("../../docs/registro-sesiones/ejemplos/" + nombre)), StandardCharsets.UTF_8);
    }

    private static PlanArchivo plan(long cicloId, String titulo, String primeraFecha) {
        return new PlanArchivo(PlanArchivo.FORMATO, PlanArchivo.VERSION, cicloId, titulo,
                List.of(new com.running.registro.SemanaArchivo(1, primeraFecha, "BASE")), List.of(),
                List.of(new SesionPlan("s-" + cicloId, 1, 1, "LARGA", null, "LARGA", 1, 60, 8.5, List.of())));
    }

    private static RegistroArchivo registroConUnaSalida() {
        SalidaRegistro s = new SalidaRegistro("x", null, "2026-11-01T09:00:00", 1800, 4000, null, null, null, 3, null, "manual", null);
        return new RegistroArchivo(RegistroArchivo.FORMATO, RegistroArchivo.VERSION, List.of(s));
    }

    private long cuantos(String carpeta, String prefijo) throws IOException {
        try (Stream<Path> s = Files.list(dir.resolve(carpeta))) {
            return s.filter(p -> p.getFileName().toString().startsWith(prefijo)).count();
        }
    }

    @Test
    void escrituraAtomicaNoDejaTemporales() throws IOException {
        Path destino = dir.resolve("a").resolve("x.json");
        Almacen.escribirAtomico(destino, "uno");
        assertEquals("uno", Almacen.leerTexto(destino));
        Almacen.escribirAtomico(destino, "dos");
        assertEquals("dos", Almacen.leerTexto(destino));
        assertEquals(1, cuantos("a", ""));
    }

    @Test
    void guardaYRelee() throws IOException {
        Almacen a = new Almacen(dir);
        assertEquals(List.of(), a.planes());
        PlanArchivo ejemplo = JsonRunning.planDeJson(ejemplo("running-plan.json"));
        a.guardarPlan(ejemplo);
        assertEquals(ejemplo, new Almacen(dir).planes().get(0));
    }

    @Test
    void planActivo() throws IOException {
        Almacen a = new Almacen(dir);
        assertNull(a.activo());
        a.guardarPlan(plan(5, "Diciembre", "2026-12-01"));
        a.guardarPlan(plan(2, "Octubre", "2026-10-26"));
        // Ordenados por la fecha de la primera sesión.
        assertEquals(2L, a.planes().get(0).cicloId());
        assertEquals(5L, a.planes().get(1).cicloId());
        a.activar(2);
        assertEquals(2L, new Almacen(dir).activo());
        a.borrarPlan(2);
        assertEquals(1, a.planes().size());
        assertNull(a.activo());
        assertEquals(0, cuantos("planes", "2."));
    }

    @Test
    void borrarPlan_conservaRegistro() throws IOException {
        Almacen a = new Almacen(dir);
        a.guardarPlan(plan(2, "Octubre", "2026-10-26"));
        a.guardarRegistro(2, registroConUnaSalida());
        a.borrarPlan(2);
        assertNull(a.plan(2));
        assertEquals(1, a.registro(2).salidas().size());
        // Si el plan vuelve a cargarse, lo hecho sigue ahí.
        a.guardarPlan(plan(2, "Octubre", "2026-10-26"));
        assertEquals(1, new Almacen(dir).registro(2).salidas().size());
    }

    @Test
    void registroVacioSiNadaSeGuardo() {
        RegistroArchivo r = new Almacen(dir).registro(9);
        assertEquals(RegistroArchivo.FORMATO, r.formato());
        assertTrue(r.salidas().isEmpty());
    }

    @Test
    void recargarPlan_conservaRegistro() throws IOException {
        Almacen a = new Almacen(dir);
        a.guardarPlan(plan(3, "Versión 1", "2026-10-26"));
        a.guardarRegistro(3, registroConUnaSalida());
        a.guardarPlan(plan(3, "Versión 2", "2026-10-26"));
        assertEquals(1, a.planes().size());
        assertEquals("Versión 2", a.planes().get(0).titulo());
        assertEquals(1, new Almacen(dir).registro(3).salidas().size());
    }

    @Test
    void archivoRotoSeApartaYSeSaltea() throws IOException {
        Files.createDirectories(dir.resolve("planes"));
        Files.write(dir.resolve("planes").resolve("9.json"), "{roto".getBytes(StandardCharsets.UTF_8));
        Almacen a = new Almacen(dir);
        a.guardarPlan(plan(1, "Bueno", "2026-10-26"));
        assertEquals(1, a.planes().size());
        assertFalse(Files.exists(dir.resolve("planes").resolve("9.json")));
        assertEquals(1, cuantos("planes", "9.json.roto-"));
        Files.createDirectories(dir.resolve("registros"));
        Files.write(dir.resolve("registros").resolve("1.json"), "{roto".getBytes(StandardCharsets.UTF_8));
        assertTrue(a.registro(1).salidas().isEmpty());
        assertEquals(1, cuantos("registros", "1.json.roto-"));
    }

    @Test
    void preferencias() throws IOException {
        Almacen a = new Almacen(dir);
        assertFalse(a.oscuro());
        a.oscuro(true);
        a.activar(3);
        Almacen otra = new Almacen(dir);
        assertTrue(otra.oscuro());
        assertEquals(3L, otra.activo());
    }

    @Test
    void versionNueva_noApartaElRegistro() throws IOException {
        Files.createDirectories(dir.resolve("registros"));
        Path archivo = dir.resolve("registros").resolve("1.json");
        Files.write(archivo, "{\"formato\":\"running-registro\",\"version\":99,\"salidas\":[]}".getBytes(StandardCharsets.UTF_8));
        Almacen a = new Almacen(dir);
        RegistroIlegibleException e = assertThrows(RegistroIlegibleException.class, () -> a.registro(1));
        assertTrue(e.getMessage().contains("más nueva"));
        assertTrue(Files.exists(archivo));
        assertEquals(0, cuantos("registros", "1.json.roto-"));
    }

    @Test
    void ioException_noApartaElRegistro() throws IOException {
        // Un directorio donde debería haber un archivo: leerlo da IOException, que no es daño del contenido.
        Path archivo = dir.resolve("registros").resolve("1.json");
        Files.createDirectories(archivo);
        Almacen a = new Almacen(dir);
        assertThrows(RegistroIlegibleException.class, () -> a.registro(1));
        assertTrue(Files.isDirectory(archivo));
        assertEquals(0, cuantos("registros", "1.json.roto-"));
    }

    @Test
    void activoDanado_noRompe() throws IOException {
        Files.write(dir.resolve("preferencias.json"), "{\"activo\":\"abc\",\"oscuro\":[1]}".getBytes(StandardCharsets.UTF_8));
        Almacen a = new Almacen(dir);
        assertNull(a.activo());
        assertFalse(a.oscuro());
        a.activar(4);
        assertEquals(4L, a.activo());
    }

    @Test
    void siFallaLaEscrituraNoQuedaElTemporal() throws IOException {
        // El destino es un directorio no vacío: el rename falla y el .tmp se borra.
        Path destino = dir.resolve("d").resolve("x.json");
        Files.createDirectories(destino);
        Files.write(destino.resolve("dentro"), new byte[]{1});
        assertThrows(IOException.class, () -> Almacen.escribirAtomico(destino, "texto"));
        assertEquals(1, cuantos("d", ""));
    }

    @Test
    void runnerUp_carpetaYVistosSeGuardan() throws IOException {
        Almacen a = new Almacen(dir);
        assertNull(a.carpetaRunnerUp());
        assertTrue(a.vistosRunnerUp().isEmpty());

        a.carpetaRunnerUp("content://carpeta");
        a.marcarVistosRunnerUp(List.of("a.tcx|1", "b.tcx|2"));
        a.marcarVistosRunnerUp(List.of("b.tcx|2", "c.tcx|3"));

        Almacen otra = new Almacen(dir);
        assertEquals("content://carpeta", otra.carpetaRunnerUp());
        assertEquals(java.util.Set.of("a.tcx|1", "b.tcx|2", "c.tcx|3"), otra.vistosRunnerUp());
    }

    @Test
    void configDeVozYBanda() throws Exception {
        Almacen a = new Almacen(dir);
        assertEquals(com.running.app.grabacion.ConfigVoz.porDefecto(), a.configVoz());
        var c = new com.running.app.grabacion.ConfigVoz(null, 5,
                java.util.List.of(com.running.app.grabacion.ConfigVoz.Dato.FC), false);
        a.configVoz(c);
        assertEquals(c, new Almacen(dir).configVoz());
        a.bandaFc("AA:BB:CC:DD:EE:FF", "Banda");
        assertEquals("AA:BB:CC:DD:EE:FF", new Almacen(dir).bandaFc());
        a.bandaFc(null, null);
        assertNull(new Almacen(dir).bandaFc());
    }
}
