package com.running.service.calculo;

import static com.running.model.Distancia.*;
import static com.running.model.Fase.*;
import static com.running.model.PerfilVelocidad.SPEEDSTER;
import static com.running.model.TipoSalida.*;
import static com.running.service.calculo.RolDia.CALIDAD;
import static com.running.service.calculo.RolDia.PREVIA_CARRERA;
import static com.running.service.calculo.RolDia.RODAJE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.model.BloquePrograma;
import com.running.model.Distancia;
import com.running.model.Fase;
import com.running.model.Parametros;
import com.running.model.PlanGenerado;
import com.running.model.SemanaPlan;
import com.running.model.SesionGenerada;
import com.running.model.TipoSalida;
import com.running.service.ritmos.RitmosPrueba;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class GeneradorPlanTest {

    private static final LocalDate INICIO = LocalDate.of(2026, 11, 30);
    private static final LocalDate LEJOS = LocalDate.of(2027, 11, 4);
    private final Tablas t = Tablas.originales();

    private PlanGenerado generar(Distancia d, int nivel, int dias, LocalDate carrera, BloquePrograma... bloques) {
        return GeneradorPlan.generar(7, new Parametros(d, carrera, nivel, dias, INICIO, List.of(bloques)), t,
                RitmosPrueba.ejemplo(), SPEEDSTER);
    }

    private static List<RolDia> roles(SemanaPlan s) {
        return s.sesiones().stream().map(x -> x.dia().rol()).toList();
    }

    private static SesionGenerada larga(SemanaPlan s) {
        return s.sesiones().stream().filter(x -> x.dia().rol() == RolDia.LARGA).findFirst().orElseThrow();
    }

    @Test
    void cincoKNivel3Base() {
        SemanaPlan s = generar(K5, 3, 3, LEJOS, new BloquePrograma(BASE, 1)).semanas().get(0);
        assertEquals(25.0, s.teoriaKm(), 1e-9);
        assertEquals(List.of(CALIDAD, RODAJE, RolDia.LARGA), roles(s));
        assertEquals(List.of(1, 2, 3), s.sesiones().stream().map(x -> x.dia().numero()).toList());
        assertEquals(FUNDACION, larga(s).salida().tipo());
        assertEquals(9, larga(s).salida().nivel());
    }

    @Test
    void cincoKNivel3PicoLargaEsRodajeBase8() {
        SemanaPlan s = generar(K5, 3, 3, LEJOS, new BloquePrograma(PICO, 1)).semanas().get(0);
        assertEquals(22.5, s.teoriaKm(), 1e-9);
        assertEquals(FUNDACION, larga(s).salida().tipo());
        assertEquals(8, larga(s).salida().nivel());
    }

    @Test
    void largaNuncaPasaDel35PorCiento() {
        for (Distancia d : Distancia.values()) {
            for (int nivel = 1; nivel <= 3; nivel++) {
                for (Fase f : Fase.values()) {
                    SemanaPlan s = generar(d, nivel, 4, LEJOS, new BloquePrograma(f, 1)).semanas().get(0);
                    assertTrue(larga(s).salida().km() <= 0.35 * s.teoriaKm() + 1e-9, d + " " + nivel + " " + f);
                }
            }
        }
    }

    @Test
    void maratonNivel3PicoLargaTopada() {
        SemanaPlan s = generar(MARATON, 3, 5, LEJOS, new BloquePrograma(PICO, 1)).semanas().get(0);
        double km = larga(s).salida().km();
        assertTrue(km <= 0.35 * 84.4 + 1e-9 && km <= 32, "km " + km);
        assertTrue(km >= 0.30 * 84.4 - 3, "la larga no debería quedar tan corta: " + km);
    }

    @Test
    void mediaPicoAlternaLargas() {
        List<TipoSalida> tipos = generar(MEDIA, 2, 4, LEJOS, new BloquePrograma(PICO, 4)).semanas().stream()
                .map(s -> larga(s).salida().tipo()).toList();
        assertEquals(List.of(TipoSalida.LARGA, LARGA_FINAL_RAPIDO, TipoSalida.LARGA, LARGA_FINAL_RAPIDO), tipos);
    }

    @Test
    void dosDiasUnaCalidadYLarga() {
        for (SemanaPlan s : generar(K10, 2, 2, LEJOS, new BloquePrograma(BASE, 2), new BloquePrograma(PICO, 2))
                .semanas()) {
            assertEquals(List.of(CALIDAD, RolDia.LARGA), roles(s));
        }
    }

    @Test
    void cuatroDiasCalidadesEnDiasNoSeguidos() {
        SemanaPlan s = generar(K10, 3, 4, LEJOS, new BloquePrograma(PICO, 1)).semanas().get(0);
        List<RolDia> r = roles(s);
        assertEquals(4, r.size());
        assertEquals(CALIDAD, r.get(0));
        assertEquals(RODAJE, r.get(1));
        assertEquals(RolDia.LARGA, r.get(3));
    }

    @Test
    void balanceDentroDelRangoOAviso() {
        PlanGenerado plan = generar(K5, 3, 3, LEJOS, new BloquePrograma(BASE, 3), new BloquePrograma(PICO, 3),
                new BloquePrograma(TAPER, 1));
        for (SemanaPlan s : plan.semanas()) {
            Rango r = t.balance().get(s.semana().fase());
            boolean enRango = s.balanceBaja() >= r.min() - 1e-9 && s.balanceBaja() <= r.max() + 1e-9;
            boolean avisada = plan.avisos().stream().anyMatch(a -> a.startsWith("Semana " + s.semana().numero() + ":"));
            assertTrue(enRango || avisada, "semana " + s.semana().numero() + " balance " + s.balanceBaja());
        }
    }

    @Test
    void semanaDeCarrera() {
        PlanGenerado plan = generar(K5, 3, 3, LocalDate.of(2027, 1, 31), new BloquePrograma(BASE, 4),
                new BloquePrograma(PICO, 4), new BloquePrograma(TAPER, 1));
        SemanaPlan s = plan.semanas().get(8);
        assertEquals(List.of(PREVIA_CARRERA, PREVIA_CARRERA, RolDia.CARRERA), roles(s));
        assertEquals(25, s.sesiones().get(0).salida().minutos(), 1e-9);
        assertEquals(20, s.sesiones().get(1).salida().minutos(), 1e-9);
        assertEquals(RECUPERACION, s.sesiones().get(0).salida().tipo());
        assertEquals(LocalDate.of(2027, 1, 31), s.sesiones().get(2).dia().fecha());
        assertEquals(TipoSalida.CARRERA, s.sesiones().get(2).salida().tipo());
    }

    @Test
    void ultimaLargaOchoDiasAntes5K() {
        PlanGenerado plan = generar(K5, 3, 3, LocalDate.of(2027, 1, 24), new BloquePrograma(BASE, 4),
                new BloquePrograma(PICO, 4));
        assertTrue(roles(plan.semanas().get(5)).contains(RolDia.LARGA));
        assertEquals(List.of(CALIDAD, RODAJE, RODAJE), roles(plan.semanas().get(6)));
    }

    @Test
    void ultimaLargaCatorceDiasAntesMaraton() {
        PlanGenerado plan = generar(MARATON, 2, 4, LocalDate.of(2027, 1, 24), new BloquePrograma(BASE, 4),
                new BloquePrograma(PICO, 4));
        assertTrue(roles(plan.semanas().get(5)).contains(RolDia.LARGA));
        assertTrue(!roles(plan.semanas().get(6)).contains(RolDia.LARGA));
    }

    @Test
    void taperCalidadEnNivelesBajos() {
        PlanGenerado plan = generar(K5, 3, 3, LEJOS, new BloquePrograma(BASE, 1), new BloquePrograma(TAPER, 2));
        for (SemanaPlan s : plan.semanas().subList(1, 3)) {
            SesionGenerada c = s.sesiones().get(0);
            assertEquals(CALIDAD, c.dia().rol());
            int niveles = t.menu().get(c.salida().tipo()).size();
            assertTrue(c.salida().nivel() <= Math.max(1, niveles / 2), "nivel " + c.salida().nivel());
        }
    }

    @Test
    void calidadSubeDeANivelDentroDeLaFase() {
        PlanGenerado plan = generar(K5, 3, 3, LEJOS, new BloquePrograma(PICO, 5));
        // Pico de 5K alterna Intervalos largos, cortos y tempo: las semanas 1 y 4 son del mismo tipo.
        SesionGenerada s1 = plan.semanas().get(0).sesiones().get(0);
        SesionGenerada s4 = plan.semanas().get(3).sesiones().get(0);
        assertEquals(s1.salida().tipo(), s4.salida().tipo());
        assertTrue(s4.salida().nivel() >= s1.salida().nivel());
        assertNotEquals(plan.semanas().get(0).sesiones().get(0).salida().tipo(),
                plan.semanas().get(1).sesiones().get(0).salida().tipo());
    }

    @Test
    void idsPorDia() {
        PlanGenerado plan = generar(K5, 3, 3, LocalDate.of(2026, 12, 16), new BloquePrograma(BASE, 3));
        assertEquals("c7-s1-d1", plan.semanas().get(0).sesiones().get(0).id());
        assertEquals("c7-s3-carrera", plan.semanas().get(2).sesiones().get(2).id());
    }

    @Test
    void ritmosViejosAvisan() {
        var viejos = RitmosPrueba.ejemplo();
        viejos = new com.running.model.RitmosMcMillan(viejos.entrenamiento(), viejos.speed(), viejos.sprint(),
                viejos.origen(), viejos.objetivo(), INICIO.minusDays(60));
        PlanGenerado plan = GeneradorPlan.generar(7, new Parametros(K5, LEJOS, 3, 3, INICIO,
                List.of(new BloquePrograma(BASE, 1))), t, viejos, SPEEDSTER);
        assertTrue(plan.avisos().contains("Tus ritmos de McMillan tienen más de 8 semanas: conviene actualizarlos."));
    }

    @Test
    void carreraMartesTieneUnaSolaPrevia() {
        PlanGenerado plan = generar(K5, 3, 3, LocalDate.of(2027, 1, 26), new BloquePrograma(BASE, 4),
                new BloquePrograma(PICO, 4), new BloquePrograma(TAPER, 1));
        SemanaPlan s = plan.semanas().get(8);
        assertEquals(List.of(PREVIA_CARRERA, RolDia.CARRERA), roles(s));
        assertEquals(20, s.sesiones().get(0).salida().minutos(), 1e-9);
    }

    @Test
    void carreraLunesSinPrevias() {
        PlanGenerado plan = generar(K5, 3, 3, LocalDate.of(2027, 1, 25), new BloquePrograma(BASE, 4),
                new BloquePrograma(PICO, 4), new BloquePrograma(TAPER, 1));
        assertEquals(List.of(RolDia.CARRERA), roles(plan.semanas().get(8)));
    }

    @Test
    void siUnaCalidadNoLlegaAlBalanceSePasaAOtraDeLaFase() {
        // 5K, 3 días: un Final rápido tiene como mucho 15' en Z3 y deja la semana en ~93 % suave; se usa Intervalos cortos.
        PlanGenerado plan = generar(K5, 3, 3, LEJOS, new BloquePrograma(BASE, 4));
        for (SemanaPlan s : plan.semanas()) {
            assertEquals(SERIES_CORTAS, s.sesiones().get(0).salida().tipo(), "semana " + s.semana().numero());
            Rango r = t.balance().get(BASE);
            assertTrue(s.balanceBaja() >= r.min() - 1e-9 && s.balanceBaja() <= r.max() + 1e-9,
                    "semana " + s.semana().numero() + " " + s.balanceBaja());
        }
        assertTrue(plan.avisos().stream().noneMatch(x -> x.startsWith("Semana")), plan.avisos().toString());
    }
}
