package com.running.registro;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.running.model.TipoSalida;
import com.running.service.calculo.Textos;
import java.util.Map;
import org.junit.jupiter.api.Test;

class NombresTipoTest {

    private static final Map<String, String> ESPERADOS = Map.ofEntries(
            Map.entry("RECUPERACION", "Recuperación"), Map.entry("FUNDACION", "Fundación"),
            Map.entry("LARGA", "Larga"), Map.entry("FINAL_RAPIDO", "Final rápido"), Map.entry("TEMPO", "Tempo"),
            Map.entry("CRUCERO", "Crucero"), Map.entry("LARGA_VELOCIDAD", "Larga con velocidad"),
            Map.entry("LARGA_FINAL_RAPIDO", "Larga con final rápido"), Map.entry("FARTLEK", "Fartlek"),
            Map.entry("CUESTAS", "Cuestas"), Map.entry("SERIES_CORTAS", "Series cortas"),
            Map.entry("SERIES_LARGAS", "Series largas"), Map.entry("SERIES_MIXTAS", "Series mixtas"),
            Map.entry("CARRERA", "Carrera"));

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
