package com.running.service.calculo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import com.running.model.Distancia;
import com.running.model.Fase;
import com.running.model.Parametros;
import com.running.model.PlanGenerado;
import com.running.model.SemanaPlan;
import com.running.model.SesionGenerada;
import com.running.model.TipoSalida;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Compara el plan generado (7 días) con las grillas del libro transcritas en {@code control-libro.json}.
 * No se comparan las dos celdas «?» ni la Marathon Simulator Run (semanas con {@code simulador}).
 */
class ControlLibroTest {

    record SemanaLibro(int semana, String fase, String martes, String viernes, int balance, boolean simulador) {}

    record PlanLibro(String distancia, int nivel, int cargaSemana1, int cargaPico, int semanaPico, List<SemanaLibro> semanas) {}

    /**
     * Fracción mínima de semanas a 5 puntos o menos del libro. Es 80 % y no más porque el motor genera por reglas
     * (rangos de balance por fase) y el libro imprime valores a mano: en maratón difiere en las semanas de
     * transición base-pico y en la base del nivel 3.
     */
    private static final double UMBRAL_SEMANAS = 0.8;

    private static final LocalDate HOY = LocalDate.of(2026, 11, 2);

    private static List<PlanLibro> planes() {
        try (Reader r = new InputStreamReader(
                ControlLibroTest.class.getResourceAsStream("/control-libro.json"), StandardCharsets.UTF_8)) {
            return List.of(new Gson().fromJson(r, PlanLibro[].class));
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static PlanGenerado generar(PlanLibro libro, Tablas t) {
        // La carrera es el domingo de la última semana del libro.
        LocalDate carrera = HOY.plusWeeks(libro.semanas().size() - 1L).plusDays(6);
        Parametros p = new Parametros(Distancia.valueOf(libro.distancia()), carrera, libro.nivel(), 7, 170, HOY);
        return GeneradorPlan.generar(1, p, t, null);
    }

    @Test
    void hayDocePlanes() {
        assertEquals(12, planes().size());
    }

    @Test
    void cargaDeLaSemana1YDelPico() {
        Tablas t = Tablas.originales();
        for (PlanLibro libro : planes()) {
            PlanGenerado plan = generar(libro, t);
            String clave = libro.distancia() + " n" + libro.nivel();

            assertEquals(libro.semanas().size(), plan.semanas().size(), clave);
            assertEquals(libro.cargaSemana1(), plan.semanas().get(0).planilla(), libro.cargaSemana1() * 0.10, clave + " semana 1");
            assertEquals(libro.cargaPico(), plan.semanas().get(libro.semanaPico() - 1).planilla(),
                    libro.cargaPico() * 0.10, clave + " pico");
        }
    }

    @Test
    void balanceDeCadaSemana() {
        Tablas t = Tablas.originales();
        List<String> problemas = new ArrayList<>();
        for (PlanLibro libro : planes()) {
            PlanGenerado plan = generar(libro, t);
            int comparadas = 0;
            int dentro = 0;
            for (SemanaLibro sl : libro.semanas()) {
                if (sl.simulador()) continue;
                SemanaPlan sp = plan.semanas().get(sl.semana() - 1);
                // La semana de la carrera no se compara.
                if (sp.sesiones().stream().anyMatch(x -> x.dia().carrera())) continue;
                double generado = sp.balanceBaja() * 100;
                double dif = Math.abs(sl.balance() - generado);
                comparadas++;
                if (dif <= 5.0) dentro++;
                if (dif > 8.0) {
                    problemas.add(String.format("%s n%d semana %d: libro %d, generado %.1f (más de 8 puntos)",
                            libro.distancia(), libro.nivel(), sl.semana(), sl.balance(), generado));
                }
                if (dif > 5.0) {
                    System.out.printf("fuera de 5: %s n%d semana %d: libro %d, generado %.1f%n",
                            libro.distancia(), libro.nivel(), sl.semana(), sl.balance(), generado);
                }
            }
            if (dentro < UMBRAL_SEMANAS * comparadas) {
                problemas.add(String.format("%s n%d: solo %d de %d semanas a 5 puntos o menos", libro.distancia(),
                        libro.nivel(), dentro, comparadas));
            }
        }
        assertTrue(problemas.isEmpty(), String.join("\n", problemas));
    }

    @Test
    void tiposDeCalidadEnPico() {
        Tablas t = Tablas.originales();
        for (PlanLibro libro : planes()) {
            PlanGenerado plan = generar(libro, t);
            Set<String> tiposLibro = new HashSet<>();
            for (SemanaLibro sl : libro.semanas()) {
                if (!sl.fase().equals("Pico") || sl.simulador()) continue;
                if (sl.martes() != null) tiposLibro.add(sl.martes());
                if (sl.viernes() != null) tiposLibro.add(sl.viernes());
            }
            int duros = 0;
            int coinciden = 0;
            for (SemanaLibro sl : libro.semanas()) {
                if (!sl.fase().equals("Pico") || sl.simulador()) continue;
                SemanaPlan sp = plan.semanas().get(sl.semana() - 1);
                assertEquals(Fase.PICO, sp.semana().fase());
                for (SesionGenerada s : sp.sesiones()) {
                    if (!s.dia().duro()) continue;
                    duros++;
                    if (tiposLibro.contains(s.salida().tipo().name())) coinciden++;
                }
            }
            assertTrue(duros > 0);
            assertTrue(coinciden >= 0.6 * duros,
                    libro.distancia() + " n" + libro.nivel() + ": " + coinciden + " de " + duros + " duros usan tipos del libro " + tiposLibro);
        }
    }
}
