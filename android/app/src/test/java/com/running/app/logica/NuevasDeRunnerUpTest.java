package com.running.app.logica;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.running.app.logica.NuevasDeRunnerUp.Archivo;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class NuevasDeRunnerUpTest {

    @Test
    void soloTcx_sinImportarMayusculas() {
        var l = List.of(new Archivo("a.tcx", 10), new Archivo("b.TCX", 20), new Archivo("c.gpx", 30),
                new Archivo("d.txt", 40), new Archivo("tcx", 50));
        assertEquals(List.of("a.tcx|10", "b.TCX|20"), NuevasDeRunnerUp.nuevas(l, Set.of()));
    }

    @Test
    void sacaLosVistos_yUnArchivoModificadoVuelveANombrarse() {
        var l = List.of(new Archivo("a.tcx", 10), new Archivo("b.tcx", 20), new Archivo("c.tcx", 30));
        assertEquals(List.of("a.tcx|10", "c.tcx|30"), NuevasDeRunnerUp.nuevas(l, Set.of("b.tcx|20", "x.tcx|1")));
        assertEquals(List.of("b.tcx|21"), NuevasDeRunnerUp.nuevas(List.of(new Archivo("b.tcx", 21)),
                Set.of("b.tcx|20")));
    }

    @Test
    void ordenadasPorModificado_yEmpatePorNombre() {
        var l = List.of(new Archivo("z.tcx", 30), new Archivo("b.tcx", 10), new Archivo("a.tcx", 10),
                new Archivo("m.tcx", 20));
        assertEquals(List.of("a.tcx|10", "b.tcx|10", "m.tcx|20", "z.tcx|30"), NuevasDeRunnerUp.nuevas(l, Set.of()));
    }

    @Test
    void vacios() {
        assertEquals(List.of(), NuevasDeRunnerUp.nuevas(List.of(), Set.of()));
        assertEquals(List.of(), NuevasDeRunnerUp.nuevas(List.of(new Archivo("a.tcx", 1)), Set.of("a.tcx|1")));
    }

    @Test
    void clave() {
        assertEquals("a.tcx|10", NuevasDeRunnerUp.clave(new Archivo("a.tcx", 10)));
    }
}
