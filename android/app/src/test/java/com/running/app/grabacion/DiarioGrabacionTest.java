package com.running.app.grabacion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.File;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DiarioGrabacionTest {

    @TempDir
    Path carpeta;

    @Test
    void diarioConservaLaZapatilla() throws Exception {
        DiarioGrabacion d = new DiarioGrabacion(new File(carpeta.toFile(), "diario"));
        d.empezar(7, "ses", false, "z1");
        d.punto(new PuntoGps(1000, -34.6, -58.4, null, 5, null));
        d.cerrar();
        DiarioGrabacion.Rearmado r = d.leer();
        assertEquals("z1", r.idZapatilla());
        assertEquals(7, r.cicloId());
        assertEquals("ses", r.idSesion());
        assertEquals(1, r.recorrido().marcas().size());
    }

    @Test
    void unDiarioDeAntesNoTieneZapatilla() {
        DiarioGrabacion.Rearmado r = DiarioGrabacion.rearmar(List.of("S,7,-", "P,1000,-34.6,-58.4,,5.0,"));
        assertNull(r.idZapatilla());
        assertNull(r.idSesion());
    }
}
