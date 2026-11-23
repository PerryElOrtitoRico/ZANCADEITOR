package com.running.service.ritmos;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.model.RangoRitmo;
import com.running.model.RitmosMcMillan;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ValidadorRitmosTest {

    private static RitmosMcMillan conEntrenamiento(String clave, RangoRitmo rango) {
        RitmosMcMillan e = RitmosPrueba.ejemplo();
        Map<String, RangoRitmo> m = new HashMap<>(e.entrenamiento());
        m.put(clave, rango);
        return new RitmosMcMillan(m, e.speed(), e.sprint(), e.origen(), e.objetivo(), e.cargado());
    }

    private static boolean contiene(List<String> errores, String... textos) {
        return errores.stream().anyMatch(err -> {
            for (String t : textos) if (!err.contains(t)) return false;
            return true;
        });
    }

    @Test
    void ejemploEsValido() {
        assertTrue(ValidadorRitmos.errores(RitmosPrueba.ejemplo()).isEmpty());
    }

    @Test
    void ordenIncorrectoFalla() {
        List<String> errores = ValidadorRitmos.errores(conEntrenamiento(RitmosMcMillan.EASY, new RangoRitmo(360, 370)));
        assertTrue(contiene(errores, "Easy", "Tempo"), errores.toString());
    }

    @Test
    void rangoInvertidoFalla() {
        List<String> errores = ValidadorRitmos.errores(conEntrenamiento(RitmosMcMillan.RECOVERY, new RangoRitmo(471, 438)));
        assertTrue(contiene(errores, "Recovery"), errores.toString());
    }

    @Test
    void fueraDeLimitesFalla() {
        List<String> errores = ValidadorRitmos.errores(conEntrenamiento(RitmosMcMillan.LONG, new RangoRitmo(404, 750)));
        assertTrue(contiene(errores, "entre 2:30 y 12:00"), errores.toString());
    }
}
