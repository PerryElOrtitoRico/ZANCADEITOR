package com.running.registro;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.running.model.TipoSalida;
import com.running.service.calculo.Textos;
import java.util.Map;
import org.junit.jupiter.api.Test;

class NombresTipoTest {

    private static final Map<String, String> ESPERADOS = Map.ofEntries(
            Map.entry("RECUPERACION", "Rodaje de recuperación"), Map.entry("FUNDACION", "Rodaje base"),
            Map.entry("LARGA", "Tirada larga"), Map.entry("LARGA_FINAL_RAPIDO", "Tirada larga con final rápido"),
            Map.entry("FINAL_RAPIDO", "Final rápido"), Map.entry("TEMPO", "Tempo"),
            Map.entry("CRUCERO", "Intervalos de crucero"), Map.entry("SERIES_CORTAS", "Intervalos cortos"),
            Map.entry("SERIES_LARGAS", "Intervalos largos"), Map.entry("CARRERA", "Carrera"));

    @Test
    void todosLosTiposSeEscribenIgualEnLaPcYEnElCelular() {
        for (TipoSalida t : TipoSalida.values()) {
            assertEquals(ESPERADOS.get(t.name()), NombresTipo.de(t.name()), t.name());
            assertEquals(NombresTipo.de(t.name()), Textos.nombre(t), t.name());
        }
        assertEquals(TipoSalida.values().length, ESPERADOS.size());
    }

    @Test
    void unTipoDesconocidoNoRompe() {
        assertEquals("Tipo nuevo", NombresTipo.de("TIPO_NUEVO"));
        assertEquals("", NombresTipo.de(null));
    }
}
