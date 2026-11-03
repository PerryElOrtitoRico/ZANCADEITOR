package com.running.app.logica;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.registro.AnotacionSesion;
import com.running.registro.RegistroArchivo;

import java.util.List;

import org.junit.jupiter.api.Test;

class AnotacionesSesionTest {

    private static RegistroArchivo vacio() {
        return new RegistroArchivo(RegistroArchivo.FORMATO, RegistroArchivo.VERSION, List.of());
    }

    @Test
    void guardaYReemplazaSinDuplicar() {
        RegistroArchivo r = AnotacionesSesion.guardar(vacio(), "c1-s1", 5, null, "primera");
        r = AnotacionesSesion.guardar(r, "c1-s1", 5, 4, "segunda");
        assertEquals(1, r.anotaciones().size());
        assertEquals(new AnotacionSesion("c1-s1", 5, 4, "segunda"), AnotacionesSesion.de(r, "c1-s1"));
        assertNull(AnotacionesSesion.de(r, "c1-s2"));
    }

    @Test
    void sinCambios_devuelveElMismoRegistro() {
        RegistroArchivo r = AnotacionesSesion.guardar(vacio(), "c1-s1", 5, 4, "nota");
        assertSame(r, AnotacionesSesion.guardar(r, "c1-s1", 5, 4, "nota"));
        // abrir la pantalla sin anotar nada no crea una anotación vacía
        RegistroArchivo v = vacio();
        assertSame(v, AnotacionesSesion.guardar(v, "c1-s1", null, null, ""));
    }

    @Test
    void notaSeRecortaYVaciaEsNull() {
        RegistroArchivo r = AnotacionesSesion.guardar(vacio(), "c1-s1", 3, null, "  hola  ");
        assertEquals("hola", AnotacionesSesion.de(r, "c1-s1").nota());
        r = AnotacionesSesion.guardar(r, "c1-s1", 3, null, "   ");
        assertNull(AnotacionesSesion.de(r, "c1-s1").nota());
    }

    @Test
    void notaDeMasDe500CaracteresSeRechaza() {
        String larga = "x".repeat(AnotacionesSesion.MAX_NOTA + 1);
        assertThrows(IllegalArgumentException.class, () -> AnotacionesSesion.guardar(vacio(), "c1-s1", null, null, larga));
        RegistroArchivo r = AnotacionesSesion.guardar(vacio(), "c1-s1", null, null, "x".repeat(AnotacionesSesion.MAX_NOTA));
        assertEquals(500, AnotacionesSesion.de(r, "c1-s1").nota().length());
    }

    @Test
    void dejarTodoSinAnotarQuitaLaAnotacion() {
        RegistroArchivo r = AnotacionesSesion.guardar(vacio(), "c1-s1", 3, 2, "x");
        r = AnotacionesSesion.guardar(r, "c1-s1", null, null, "");
        assertTrue(r.anotaciones().isEmpty());
    }
}
