package com.running.panel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.registro.PlanArchivo;
import com.running.registro.RegistroArchivo;
import com.running.registro.SalidaRegistro;
import com.running.registro.SesionPlan;
import com.sun.net.httpserver.HttpServer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import panel.cliente.ConexionPanel;
import panel.core.ColaLocal;
import panel.core.Registro;

class EnvioRegistroTest {

    private static final long AHORA = 1_700_000_000_000L;

    @TempDir
    Path carpeta;

    private HttpServer servidor;
    private final List<String> cuerpos = new CopyOnWriteArrayList<>();

    @BeforeEach
    void levantarServidor() throws Exception {
        servidor = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        servidor.createContext("/", ex -> {
            cuerpos.add(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            ex.sendResponseHeaders(200, -1);
            ex.close();
        });
        servidor.start();
    }

    @AfterEach
    void bajarServidor() {
        servidor.stop(0);
    }

    private ConexionPanel conexionActiva() throws Exception {
        ConexionPanel.guardarConfig(carpeta, "http://127.0.0.1:" + servidor.getAddress().getPort(),
                "token-de-prueba-123", "pc", true);
        return ConexionPanel.abrir(carpeta);
    }

    private static void esperar(BooleanSupplier cond) throws InterruptedException {
        long limite = System.nanoTime() + 5_000_000_000L;
        while (!cond.getAsBoolean() && System.nanoTime() < limite) Thread.sleep(20);
    }

    private static PlanArchivo plan(String... tipos) {
        List<SesionPlan> sesiones = new ArrayList<>();
        for (int i = 0; i < tipos.length; i++) {
            sesiones.add(new SesionPlan("s" + (i + 1), 2, i + 1, "RODAJE", null, tipos[i], 1, 30, 4, List.of()));
        }
        return new PlanArchivo(PlanArchivo.FORMATO, PlanArchivo.VERSION, 7, "10K", List.of(), List.of(), sesiones);
    }

    private static SalidaRegistro salida(String id, String idPlan, String dia, int segundos, int metros) {
        return new SalidaRegistro(id, idPlan, "2026-11-" + dia + "T08:00:00", segundos, metros, null, null, null, 3,
                null, "manual", null);
    }

    private static RegistroArchivo reg(SalidaRegistro... s) {
        return new RegistroArchivo(RegistroArchivo.FORMATO, RegistroArchivo.VERSION, List.of(s));
    }

    private static List<String> ids(ColaLocal cola) {
        return cola.pendientes().stream().map(Registro::idEnFuente).sorted().toList();
    }

    @Test
    void enviaLasSalidas() throws Exception {
        try (ConexionPanel c = conexionActiva()) {
            var r = EnvioRegistro.enviar(c, reg(salida("a1", "s1", "03", 3000, 8000), salida("a2", "s2", "04", 1800,
                    5000)), plan("FUNDACION", "LARGA"), AHORA);
            assertTrue(r.panelActivo());
            assertEquals(2, r.enviadas());
            assertEquals(0, r.omitidas());
            esperar(() -> cuerpos.size() >= 2);
        }
        assertTrue(cuerpos.stream().anyMatch(b -> b.contains("\"idEnFuente\":\"run:a1\"")), cuerpos.toString());
        assertTrue(cuerpos.stream().anyMatch(b -> b.contains("\"idEnFuente\":\"run:a2\"")), cuerpos.toString());
    }

    @Test
    void sinConfiguracion_noHaceNada() throws Exception {
        try (ConexionPanel c = ConexionPanel.abrir(carpeta)) {
            var r = EnvioRegistro.enviar(c, reg(salida("a1", null, "03", 3000, 8000)), plan(), AHORA);
            assertFalse(r.panelActivo());
            assertEquals(0, r.enviadas());
            assertNull(EnvioRegistro.mensaje(r));
        }
        assertFalse(Files.exists(carpeta.resolve("panel-cola.jsonl")));
        assertTrue(cuerpos.isEmpty());
        assertFalse(EnvioRegistro.enviar(null, reg(salida("a1", null, "03", 3000, 8000)), plan(), AHORA)
                .panelActivo());
    }

    @Test
    void falloDelPublicador_noLanza() {
        List<String> publicadas = new ArrayList<>();
        Consumer<Registro> publicador = r -> {
            if (r.idEnFuente().equals("run:a1")) throw new IllegalStateException("cola rota");
            publicadas.add(r.idEnFuente());
        };
        var r = EnvioRegistro.enviar(publicador, "pc", reg(salida("a1", null, "03", 3000, 8000),
                salida("a2", null, "04", 3000, 8000)), null, AHORA);
        assertEquals(1, r.noEncoladas());
        assertTrue(publicadas.contains("run:a2"));
        assertTrue(r.panelActivo());
    }

    @Test
    void salidaSinSegundos_seOmite() {
        List<Registro> publicadas = new ArrayList<>();
        var r = EnvioRegistro.enviar(publicadas::add, "pc", reg(salida("a1", null, "03", 0, 8000),
                salida("a2", null, "04", 1800, 5000)), null, AHORA);
        assertEquals(1, r.enviadas());
        assertEquals(1, r.omitidas());
        assertEquals("run:a2", publicadas.stream().filter(p -> p.tipo().equals("esfuerzo")).findFirst().get()
                .idEnFuente());
    }

    @Test
    void reimportar_mismosIdYPisaLoMasNuevo() throws Exception {
        ConexionPanel.guardarConfig(carpeta, "http://127.0.0.1:" + servidor.getAddress().getPort(),
                "token-de-prueba-123", "pc", true);
        servidor.stop(0); // sin red: se ve lo que queda en cola
        try (ConexionPanel c = ConexionPanel.abrir(carpeta)) {
            var registro = reg(salida("a1", "s1", "03", 3000, 8000), salida("a2", "s2", "04", 1800, 5000));
            EnvioRegistro.enviar(c, registro, plan("FUNDACION", "LARGA"), AHORA);
            EnvioRegistro.enviar(c, registro, plan("FUNDACION", "LARGA"), AHORA + 5_000);
            var cola = new ColaLocal(carpeta.resolve("panel-cola.jsonl"));
            assertEquals(List.of("run:a1", "run:a2"), ids(cola));
            for (var p : cola.pendientes()) assertEquals(AHORA + 5_000, p.actualizadoEn());
        }
    }

    @Test
    void resultadosDeRitmo_soloCarrerasTemposYExtras() {
        List<Registro> publicadas = new ArrayList<>();
        // 5 km: a1 (tempo) 5:00/km, a2 (fundación, no cuenta) 4:00/km, a3 (extra) 4:30/km, a4 (carrera) 4:45/km
        var registro = reg(salida("a1", "s1", "03", 1500, 5000), salida("a2", "s2", "04", 1200, 5000),
                salida("a3", null, "05", 1350, 5000), salida("a4", "s3", "06", 1425, 5000));
        EnvioRegistro.enviar(publicadas::add, "pc", registro, plan("TEMPO", "FUNDACION", "CARRERA"), AHORA);

        List<Registro> resultados = publicadas.stream().filter(p -> p.tipo().equals("resultado")).toList();
        // solo mejora la marca: 5:00 (a1), luego 4:30 (a3); 4:45 no mejora
        assertEquals(List.of(300.0, 270.0), resultados.stream().map(Registro::valor).toList());
        assertTrue(resultados.stream().allMatch(p -> p.metrica().equals("ritmo:5")));
        assertEquals(List.of(), resultados.stream().flatMap(p -> p.errores().stream()).toList());
    }

    @Test
    void mensajeDelResumen() {
        String cola = " Si el panel no responde, quedan en cola y se mandan cuando vuelva la conexión.";
        assertNull(EnvioRegistro.mensaje(new EnvioRegistro.Resumen(false, 3, 0, 0, 0)));
        assertEquals("Se mandó 1 salida al panel." + cola,
                EnvioRegistro.mensaje(new EnvioRegistro.Resumen(true, 1, 0, 0, 0)));
        assertEquals("Se mandaron 3 salidas al panel." + cola,
                EnvioRegistro.mensaje(new EnvioRegistro.Resumen(true, 3, 0, 0, 0)));
        assertEquals("Se mandaron 2 salidas al panel y 1 resultado de ritmo. 1 quedó sin mandar por no tener"
                        + " tiempo o fecha válidos. 2 no se pudieron encolar." + cola,
                EnvioRegistro.mensaje(new EnvioRegistro.Resumen(true, 2, 1, 1, 2)));
    }

    @Test
    void salidaBorrada_mandaElBorrado_yNoCuentaParaLasMarcas() {
        List<Registro> publicadas = new ArrayList<>();
        SalidaRegistro borrada = new SalidaRegistro("a1", null, "2026-11-03T08:00:00", 1200, 5000, null, null, null, 3,
                null, "manual", null, true);
        var r = EnvioRegistro.enviar(publicadas::add, "pc", reg(borrada, salida("a2", null, "04", 1800, 5000)), null,
                AHORA);

        assertEquals(1, r.enviadas());
        assertEquals(1, r.borradas());
        Registro delBorrado = publicadas.stream().filter(p -> p.idEnFuente().equals("run:a1")).findFirst().orElseThrow();
        assertTrue(delBorrado.borrado());
        assertEquals(List.of(), delBorrado.errores());
        // la salida borrada (4:00/km) no puede ser la mejor marca: solo queda la de a2 (6:00/km)
        assertEquals(List.of(360.0), publicadas.stream().filter(p -> p.tipo().equals("resultado")).map(Registro::valor)
                .toList());
        assertEquals("Se mandó 1 salida al panel y 1 resultado de ritmo. Se mandó el borrado de 1 salida."
                + " Si el panel no responde, quedan en cola y se mandan cuando vuelva la conexión.",
                EnvioRegistro.mensaje(r));
    }
}
