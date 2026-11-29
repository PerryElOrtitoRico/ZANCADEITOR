package com.running.app.datos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.registro.JsonRunning;
import com.running.registro.PlanArchivo;
import com.running.registro.RegistroArchivo;
import com.running.registro.SalidaRegistro;
import com.running.registro.SemanaArchivo;
import com.running.registro.SesionPlan;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SincronizacionPanelTest {

    /** Un buzón en memoria: {@code aceptar=false} simula que el Panel no responde. */
    static final class BuzonFalso implements Buzon {
        final Map<String, String> contenidos = new LinkedHashMap<>();
        final Map<String, Long> fechas = new LinkedHashMap<>();
        final List<String> subidos = new ArrayList<>();
        boolean aceptar = true;

        @Override
        public boolean subir(String nombre, String json) {
            if (!aceptar) return false;
            contenidos.put(nombre, json);
            subidos.add(nombre);
            return true;
        }

        final List<String> publicados = new ArrayList<>();

        @Override
        public boolean publicar(String json) {
            if (!aceptar) return false;
            publicados.add(json);
            return true;
        }

        @Override
        public String bajar(String nombre) {
            return aceptar ? contenidos.get(nombre) : null;
        }

        @Override
        public List<String[]> listar(String prefijo) {
            List<String[]> res = new ArrayList<>();
            if (!aceptar) return res;
            for (String n : contenidos.keySet()) {
                if (n.startsWith(prefijo)) res.add(new String[]{n, String.valueOf(fechas.getOrDefault(n, 1L))});
            }
            return res;
        }
    }

    @TempDir
    Path dir;
    Almacen almacen;
    BuzonFalso buzon;
    SincronizacionPanel sync;

    @BeforeEach
    void preparar() {
        almacen = new Almacen(dir);
        buzon = new BuzonFalso();
        sync = new SincronizacionPanel(almacen, buzon);
    }

    private static PlanArchivo plan(long cicloId, String titulo) {
        return new PlanArchivo(PlanArchivo.FORMATO, PlanArchivo.VERSION, cicloId, titulo,
                List.of(new SemanaArchivo(1, "2026-11-30", "BASE")), List.of(),
                List.of(new SesionPlan("s-" + cicloId, 1, 1, "LARGA", null, "LARGA", 1, 60, 8.5, List.of())));
    }

    private void guardarRegistro(long ciclo) throws IOException {
        SalidaRegistro s = new SalidaRegistro("x" + ciclo, null, "2026-11-01T09:00:00", 1800, 4000, null, null, null, 3,
                null, "manual", null);
        almacen.guardarRegistro(ciclo, new RegistroArchivo(RegistroArchivo.FORMATO, RegistroArchivo.VERSION, List.of(s)));
    }

    @Test
    void guardarRegistro_marcaElCicloPendiente() throws IOException {
        assertEquals(Set.of(), almacen.pendientesPanel());
        guardarRegistro(7);
        assertEquals(Set.of(7L), almacen.pendientesPanel());
    }

    @Test
    void subirPendientes_subeYDesmarca() throws IOException {
        guardarRegistro(7);
        guardarRegistro(8);

        assertEquals(2, sync.subirPendientes());

        assertEquals(List.of("zancadeitor-registro-7", "zancadeitor-registro-8"), buzon.subidos);
        assertEquals(Set.of(), almacen.pendientesPanel());
        RegistroArchivo subido = JsonRunning.registroDeJson(buzon.contenidos.get("zancadeitor-registro-7"));
        assertEquals(1, subido.salidas().size());
        assertEquals(7L, subido.cicloId());
    }

    @Test
    void subirPendientes_siFallaQuedaPendiente_yDespuesSube() throws IOException {
        guardarRegistro(7);
        buzon.aceptar = false;

        assertEquals(0, sync.subirPendientes());
        assertEquals(Set.of(7L), almacen.pendientesPanel());

        buzon.aceptar = true;
        assertEquals(1, sync.subirPendientes());
        assertEquals(Set.of(), almacen.pendientesPanel());
    }

    @Test
    void subirPendientes_sinPendientes_noSubeNada() {
        assertEquals(0, sync.subirPendientes());
        assertEquals(List.of(), buzon.subidos);
    }

    @Test
    void bajarPlanes_guardaElNuevoYNoRepite() {
        buzon.contenidos.put("zancadeitor-plan-5", JsonRunning.aJson(plan(5, "Plan cinco")));
        buzon.fechas.put("zancadeitor-plan-5", 100L);

        assertEquals(List.of(5L), sync.bajarPlanes());
        assertEquals("Plan cinco", almacen.plan(5).titulo());
        assertEquals(100L, almacen.planBajado(5));
        assertEquals(List.of(), sync.bajarPlanes());
    }

    @Test
    void bajarPlanes_soloLosMasNuevos() {
        buzon.contenidos.put("zancadeitor-plan-5", JsonRunning.aJson(plan(5, "Viejo")));
        buzon.fechas.put("zancadeitor-plan-5", 100L);
        sync.bajarPlanes();

        buzon.contenidos.put("zancadeitor-plan-5", JsonRunning.aJson(plan(5, "Nuevo")));
        buzon.fechas.put("zancadeitor-plan-5", 100L);
        assertEquals(List.of(), sync.bajarPlanes());
        assertEquals("Viejo", almacen.plan(5).titulo());

        buzon.fechas.put("zancadeitor-plan-5", 200L);
        assertEquals(List.of(5L), sync.bajarPlanes());
        assertEquals("Nuevo", almacen.plan(5).titulo());
    }

    @Test
    void bajarPlanes_ignoraLoQueNoEsUnPlanValido() {
        buzon.contenidos.put("zancadeitor-plan-6", "esto no es json");
        buzon.contenidos.put("zancadeitor-plan-7", JsonRunning.aJson(plan(9, "Con otro ciclo")));
        buzon.contenidos.put("zancadeitor-plan-x", JsonRunning.aJson(plan(1, "Nombre raro")));
        buzon.contenidos.put("zancadeitor-registro-5", "{}");

        assertEquals(List.of(), sync.bajarPlanes());
        assertNull(almacen.plan(6));
        assertNull(almacen.plan(7));
        assertEquals(0L, almacen.planBajado(6));
    }

    @Test
    void bajarPlanes_sinPlanActivoLoDejaActivo() {
        buzon.contenidos.put("zancadeitor-plan-5", JsonRunning.aJson(plan(5, "Plan cinco")));
        sync.bajarPlanes();
        assertEquals(5L, almacen.activo());

        buzon.contenidos.put("zancadeitor-plan-6", JsonRunning.aJson(plan(6, "Plan seis")));
        sync.bajarPlanes();
        assertEquals(5L, almacen.activo());
    }

    @Test
    void bajarPlanes_sinConexion_noHaceNada() {
        buzon.contenidos.put("zancadeitor-plan-5", JsonRunning.aJson(plan(5, "Plan cinco")));
        buzon.aceptar = false;
        assertEquals(List.of(), sync.bajarPlanes());
        assertNotNull(almacen);
        assertFalse(dir.resolve("planes").toFile().exists());
    }

    // ---------- publicarSalidas ----------

    private static SalidaRegistro salida(String id, Integer fc, Boolean borrada, int segundos) {
        return new SalidaRegistro(id, "s-7", "2026-11-03T08:15:00", segundos, 3930, fc, null, null, 4, null, "manual",
                null, borrada);
    }

    private static RegistroArchivo registroDe(SalidaRegistro... salidas) {
        return new RegistroArchivo(RegistroArchivo.FORMATO, RegistroArchivo.VERSION, List.of(salidas),
                List.of(new com.running.registro.AnotacionSesion("s-7", 5, null, null)));
    }

    @Test
    void publicarSalidas_mandaLoNuevoConElMismoContenidoQueLaPc() {
        assertEquals(1, sync.publicarSalidas(registroDe(salida("a1", null, null, 1804)), plan(7, "P")));
        assertEquals(1, buzon.publicados.size());
        String json = buzon.publicados.get(0);
        assertTrue(json.contains("\"idEnFuente\":\"run:a1\""), json);
        assertTrue(json.contains("\"fuente\":\"running\""), json);
        assertTrue(json.contains("\"dispositivo\":\"celu\""), json);
        assertTrue(json.contains("Tirada larga \u00b7 3,93 km"), json);
        assertTrue(json.contains("comoLlegue"), json);
    }

    @Test
    void publicarSalidas_noReenviaLoIgual() {
        RegistroArchivo r = registroDe(salida("a1", null, null, 1804));
        assertEquals(1, sync.publicarSalidas(r, null));
        assertEquals(0, sync.publicarSalidas(r, null));
        assertEquals(1, buzon.publicados.size());
    }

    @Test
    void publicarSalidas_reenviaLoCorregido() {
        assertEquals(1, sync.publicarSalidas(registroDe(salida("a1", null, null, 1804)), null));
        assertEquals(1, sync.publicarSalidas(registroDe(salida("a1", 150, null, 1804)), null));
        assertEquals(2, buzon.publicados.size());
        assertTrue(buzon.publicados.get(1).contains("FC 150"));
    }

    @Test
    void publicarSalidas_mandaLaBorrada_yOmiteLaQueNoSirve() {
        int n = sync.publicarSalidas(registroDe(salida("a1", null, true, 1804), salida("a2", null, null, 0)), null);
        assertEquals(1, n);
        assertTrue(buzon.publicados.get(0).contains("\"borrado\":true"));
    }

    @Test
    void publicarSalidas_siFallaNoGuardaLaHuella_yDespuesLaManda() {
        RegistroArchivo r = registroDe(salida("a1", null, null, 1804));
        buzon.aceptar = false;
        assertEquals(0, sync.publicarSalidas(r, null));
        assertNull(almacen.huellaPanel("a1"));
        buzon.aceptar = true;
        assertEquals(1, sync.publicarSalidas(r, null));
        assertNotNull(almacen.huellaPanel("a1"));
    }

    @Test
    void publicarSalidas_conRegistroNulo_noHaceNada() {
        assertEquals(0, sync.publicarSalidas(null, null));
    }
}
