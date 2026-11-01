package com.running.app.logica;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import org.junit.jupiter.api.Test;

class TipoArchivoTest {

    private static byte[] b(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void reconocePorElContenidoNoPorElTipo() throws Exception {
        byte[] tcx = Files.readAllBytes(Paths.get("../../src/test/resources/tcx/mi-fitness-resumen.tcx"));
        byte[] plan = Files.readAllBytes(Paths.get("../../docs/registro-sesiones/ejemplos/running-plan.json"));
        assertEquals(TipoArchivo.TCX, TipoArchivo.de(tcx));
        assertEquals(TipoArchivo.PLAN, TipoArchivo.de(plan));
    }

    @Test
    void conBomYEspacios() {
        assertEquals(TipoArchivo.PLAN, TipoArchivo.de(b("﻿  \n{\"formato\":\"running-plan\"}")));
        assertEquals(TipoArchivo.TCX, TipoArchivo.de(b("﻿\n<?xml version=\"1.0\"?><TrainingCenterDatabase></TrainingCenterDatabase>")));
    }

    @Test
    void otrosArchivos() {
        assertEquals(TipoArchivo.OTRO, TipoArchivo.de(b("hola")));
        assertEquals(TipoArchivo.OTRO, TipoArchivo.de(b("")));
        assertEquals(TipoArchivo.OTRO, TipoArchivo.de(b("<html><body>x</body></html>")));
        assertEquals(TipoArchivo.OTRO, TipoArchivo.de(b("{\"formato\":\"otra-cosa\"}")));
        assertEquals(TipoArchivo.OTRO, TipoArchivo.de(null));
    }
}
