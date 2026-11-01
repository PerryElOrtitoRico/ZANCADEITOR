package com.running.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.running.registro.ActividadTcx;
import com.running.registro.JsonRunning;
import com.running.registro.LectorTcx;
import com.running.registro.PlanArchivo;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import org.junit.jupiter.api.Test;

/** Comprueba que la lógica compartida con la PC (com.running.registro) está disponible y anda en la app. */
class CompartidoTest {

    @Test
    void leeElPlanDeEjemplo() throws IOException {
        String json = new String(Files.readAllBytes(
                Paths.get("../../docs/registro-sesiones/ejemplos/running-plan.json")), StandardCharsets.UTF_8);
        PlanArchivo plan = JsonRunning.planDeJson(json);
        assertEquals("running-plan", plan.formato());
        assertFalse(plan.sesiones().isEmpty());
    }

    @Test
    void leeElTcxReal() throws Exception {
        byte[] tcx = Files.readAllBytes(Paths.get("../../src/test/resources/tcx/mi-fitness-resumen.tcx"));
        ActividadTcx a = LectorTcx.leer(tcx);
        assertEquals(1807, a.segundos());
        assertEquals(3934, a.metros());
        assertEquals(139, a.fcMedia());
    }
}
