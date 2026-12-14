package com.running.service.calculo;

import static com.running.model.Distancia.*;
import static com.running.model.Fase.*;
import static com.running.model.PerfilVelocidad.SPEEDSTER;
import static com.running.model.TipoSalida.*;
import static com.running.model.TipoSemana.DESCARGA;
import static com.running.model.TipoSemana.SUBIDA;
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
    private final Tablas t = Tablas.originales();

    private PlanGenerado generar(Distancia d, int nivel, int dias, BloquePrograma... bloques) {
        return GeneradorPlan.generar(7, new Parametros(d, nivel, dias, INICIO, List.of(bloques)), t,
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
        SemanaPlan s = generar(K5, 3, 3, new BloquePrograma(BASE, 1)).semanas().get(0);
        assertEquals(25.0, s.teoriaKm(), 1e-9);
        // Con 3 días también hay larga: el tercer día
        assertEquals(List.of(CALIDAD, RODAJE, RolDia.LARGA), roles(s));
        assertEquals(List.of(1, 2, 3), s.sesiones().stream().map(x -> x.dia().numero()).toList());
        assertTrue(larga(s).salida().minutos() <= 75 + 1e-9);
    }

    private static SesionGenerada rodaje(SemanaPlan s) {
        return s.sesiones().stream().filter(x -> x.dia().rol() == RODAJE).findFirst().orElseThrow();
    }

    @Test
    void tresDiasLargaCreceYRodajeQuieto() {
        List<SemanaPlan> ss = generar(K5, 1, 3, new BloquePrograma(BASE, 4)).semanas();
        for (SemanaPlan s : ss) {
            assertEquals(List.of(CALIDAD, RODAJE, RolDia.LARGA), roles(s), "semana " + s.semana().numero());
            assertTrue(larga(s).salida().minutos() <= 75 + 1e-9, "semana " + s.semana().numero());
        }
        for (int i = 1; i < 3; i++) {
            assertTrue(larga(ss.get(i)).salida().minutos() > larga(ss.get(i - 1)).salida().minutos(), "larga " + i);
            assertEquals(rodaje(ss.get(0)).salida().minutos(), rodaje(ss.get(i)).salida().minutos(), 5 + 1e-9);
        }
    }

    @Test
    void largaSeConservaAlPasarAPico() {
        List<SemanaPlan> ss = generar(K5, 1, 3, new BloquePrograma(BASE, 4), new BloquePrograma(PICO, 2)).semanas();
        assertTrue(larga(ss.get(4)).salida().km() >= larga(ss.get(2)).salida().km() - 1e-9,
                larga(ss.get(2)).salida().km() + " → " + larga(ss.get(4)).salida().km());
        assertTrue(larga(ss.get(5)).salida().km() >= larga(ss.get(2)).salida().km() - 1e-9, "semana 6");
    }

    @Test
    void descargaBajaLaLargaEnProporcionAlVolumen() {
        List<SemanaPlan> ss = generar(K5, 1, 3, new BloquePrograma(BASE, 4)).semanas();
        assertEquals(DESCARGA, ss.get(3).tipo());
        double esperada = larga(ss.get(2)).salida().km() * ss.get(3).teoriaKm() / ss.get(2).teoriaKm();
        // Los niveles de Fundación van de a ~0,7 km: el más cercano queda a menos de medio escalón
        assertEquals(esperada, larga(ss.get(3)).salida().km(), 0.4);
    }

    @Test
    void conPocosDiasElNivelDeArranqueDeLaCalidadNoCambia() {
        // El nivel de arranque sale de los km por día con la larga del 30-35 %, como antes de la larga escalonada
        // (con km por día = volumen / días daría Tempo 5 y Tempo 3)
        SemanaPlan media = generar(MEDIA, 1, 3, new BloquePrograma(BASE, 5)).semanas().get(0);
        assertEquals(List.of(TEMPO, 4), List.of(media.sesiones().get(0).salida().tipo(), nivelCalidad(media)));
        // 5K a 2 días, semana 2 del PICO (con volumen / días daría Intervalos cortos 3)
        SemanaPlan s2 = generar(K5, 1, 2, new BloquePrograma(PICO, 5)).semanas().get(1);
        assertEquals(List.of(SERIES_CORTAS, 2), List.of(s2.sesiones().get(0).salida().tipo(), nivelCalidad(s2)));
    }

    @Test
    void dosDiasLargaTopadaOtraSalidaMinima() {
        for (SemanaPlan s : generar(K5, 3, 2, new BloquePrograma(BASE, 4)).semanas()) {
            assertTrue(larga(s).salida().minutos() <= 75 + 1e-9, "semana " + s.semana().numero());
            for (SesionGenerada x : s.sesiones()) {
                if (x.dia().rol() != CALIDAD) assertTrue(x.salida().minutos() >= 20 - 1e-9, x.toString());
            }
        }
    }

    @Test
    void baseCincoKNivel1TresDiasEntraEnElBalance() {
        // Con 3 días el balance se cuenta por pares de semanas
        PlanGenerado plan = generar(K5, 1, 3, new BloquePrograma(BASE, 4));
        for (int i = 0; i < 4; i += 2) {
            double b = balance(plan.semanas().subList(i, i + 2));
            assertTrue(b >= 0.83 && b <= 0.87, "par " + (i + 1) + ": " + b);
        }
        for (SemanaPlan s : plan.semanas()) assertEquals(s.teoriaKm(), s.planillaKm(), 1.5);
        assertTrue(plan.avisos().stream().noneMatch(a -> a.contains("balance")), plan.avisos().toString());
    }

    @Test
    void avisaCuandoElPlanQuedaMuyDebajoDeLaTeoria() {
        // 10K nivel 1 con 3 días: la larga y el rodaje topan y la planilla no sigue la rampa
        PlanGenerado plan = generar(K10, 1, 3, new BloquePrograma(BASE, 4));
        SemanaPlan s1 = plan.semanas().get(0);
        assertTrue(s1.planillaKm() < 0.9 * s1.teoriaKm(), s1.planillaKm() + " de " + s1.teoriaKm());
        for (SemanaPlan s : plan.semanas()) {
            boolean corta = s.planillaKm() < 0.9 * s.teoriaKm();
            String aviso = String.format(java.util.Locale.ROOT,
                    "Semana %d: el plan queda en %.0f km y la teoría pide %.0f km (faltan salidas más largas en el menú).",
                    s.semana().numero(), s.planillaKm(), s.teoriaKm());
            assertEquals(corta, plan.avisos().contains(aviso), aviso + " " + plan.avisos());
        }
        // 5K nivel 1 con 3 días llega a su volumen: sin avisos
        assertEquals(List.of(), generar(K5, 1, 3, new BloquePrograma(BASE, 4)).avisos());
    }

    @Test
    void conCuatroDiasCincoKTieneLarga() {
        SemanaPlan s = generar(K5, 3, 4, new BloquePrograma(PICO, 1)).semanas().get(0);
        assertEquals(RolDia.LARGA, roles(s).get(3));
    }

    @Test
    void mediaConTresDiasTieneLarga() {
        SemanaPlan s = generar(MEDIA, 2, 3, new BloquePrograma(BASE, 1)).semanas().get(0);
        assertEquals(RolDia.LARGA, roles(s).get(2));
    }

    @Test
    void taperCincoKTresDiasEntraEnElBalanceSinPasarseDeKm() {
        PlanGenerado plan = generar(K5, 2, 3, new BloquePrograma(TAPER, 1));
        SemanaPlan s = plan.semanas().get(0);
        // Los rodajes se achican cuando la calidad crece: 75/25 ±2 % sin sumar km
        assertTrue(s.balanceBaja() >= 0.73 && s.balanceBaja() <= 0.77, "suave " + s.balanceBaja());
        assertEquals(s.teoriaKm(), s.planillaKm(), 1.5);
        assertTrue(plan.avisos().stream().noneMatch(a -> a.contains("balance")), plan.avisos().toString());
    }

    @Test
    void largaNuncaPasaDel35PorCiento() {
        for (Distancia d : Distancia.values()) {
            for (int nivel = 1; nivel <= 3; nivel++) {
                for (Fase f : Fase.values()) {
                    SemanaPlan s = generar(d, nivel, 4, new BloquePrograma(f, 1)).semanas().get(0);
                    assertTrue(larga(s).salida().km() <= 0.35 * s.teoriaKm() + 1e-9, d + " " + nivel + " " + f);
                }
            }
        }
    }

    @Test
    void maratonNivel3PicoLargaTopada() {
        SemanaPlan s = generar(MARATON, 3, 5, new BloquePrograma(PICO, 1)).semanas().get(0);
        double km = larga(s).salida().km();
        assertTrue(km <= 0.35 * 84.4 + 1e-9 && km <= 32, "km " + km);
        assertTrue(km >= 0.30 * 84.4 - 3, "la larga no debería quedar tan corta: " + km);
    }

    @Test
    void mediaPicoAlternaLargas() {
        List<TipoSalida> tipos = generar(MEDIA, 2, 4, new BloquePrograma(PICO, 4)).semanas().stream()
                .map(s -> larga(s).salida().tipo()).toList();
        // La semana 4 es de descarga: con el 80 % del volumen el Final rápido no entra en el 35 %
        assertEquals(List.of(TipoSalida.LARGA, LARGA_FINAL_RAPIDO, TipoSalida.LARGA, TipoSalida.LARGA), tipos);
    }

    @Test
    void dosDiasUnaCalidadYLarga() {
        // Por pares: cada semana termina con la larga; si el par tiene una sola calidad, va en la segunda semana
        List<SemanaPlan> ss = generar(K10, 2, 2, new BloquePrograma(BASE, 2), new BloquePrograma(PICO, 2)).semanas();
        for (SemanaPlan s : ss) assertEquals(RolDia.LARGA, roles(s).get(1), "semana " + s.semana().numero());
        for (int i = 0; i < 4; i += 2) {
            long n = calidades(ss.get(i)) + calidades(ss.get(i + 1));
            assertTrue(n == 1 || n == 2, "par " + (i + 1));
            assertEquals(1, calidades(ss.get(i + 1)), "par " + (i + 1));
        }
    }

    @Test
    void cuatroDiasCalidadesEnDiasNoSeguidos() {
        SemanaPlan s = generar(K10, 3, 4, new BloquePrograma(PICO, 1)).semanas().get(0);
        List<RolDia> r = roles(s);
        assertEquals(4, r.size());
        assertEquals(CALIDAD, r.get(0));
        assertEquals(RODAJE, r.get(1));
        assertEquals(RolDia.LARGA, r.get(3));
    }

    @Test
    void balanceDentroDelRangoPorVentana() {
        // 3 días: ventanas 1-2 y 3 (BASE), 4-5 y 6 (PICO), 7 (TAPER); todas en rango, sin avisos
        PlanGenerado plan = generar(K5, 3, 3, new BloquePrograma(BASE, 3), new BloquePrograma(PICO, 3),
                new BloquePrograma(TAPER, 1));
        List<SemanaPlan> ss = plan.semanas();
        for (List<SemanaPlan> v : List.of(ss.subList(0, 2), ss.subList(2, 3), ss.subList(3, 5), ss.subList(5, 6),
                ss.subList(6, 7))) {
            Rango r = t.balance().get(v.get(0).semana().fase());
            double b = balance(v);
            assertTrue(b >= r.min() - 1e-9 && b <= r.max() + 1e-9, "semana " + v.get(0).semana().numero() + ": " + b);
        }
        assertTrue(plan.avisos().stream().noneMatch(a -> a.contains("balance")), plan.avisos().toString());
    }

    @Test
    void calidadSubeDeANivelDentroDeLaFase() {
        PlanGenerado plan = generar(MARATON, 3, 5, new BloquePrograma(PICO, 5));
        // S S S D S; las semanas 1 y 5 abren con Tempo. Sube más que los 2 niveles que puede mover el balance: es la
        // progresión y no el ajuste.
        SesionGenerada s1 = plan.semanas().get(0).sesiones().get(0);
        SesionGenerada s5 = plan.semanas().get(4).sesiones().get(0);
        assertEquals(DESCARGA, plan.semanas().get(3).tipo());
        assertEquals(TEMPO, s1.salida().tipo());
        assertEquals(TEMPO, s5.salida().tipo());
        assertTrue(s5.salida().nivel() > s1.salida().nivel() + 2, s1.salida().nivel() + " → " + s5.salida().nivel());
        assertNotEquals(plan.semanas().get(0).sesiones().get(0).salida().tipo(),
                plan.semanas().get(1).sesiones().get(0).salida().tipo());
    }

    private static int nivelCalidad(SemanaPlan s) {
        return s.sesiones().stream().filter(x -> x.dia().rol() == CALIDAD).findFirst().orElseThrow().salida().nivel();
    }

    @Test
    void cincoKNivel1BaseCuatroTieneRampa() {
        PlanGenerado plan = generar(K5, 1, 3, new BloquePrograma(BASE, 4));
        assertEquals(List.of(17.0, 18.5, 20.0, 16.0), plan.semanas().stream().map(SemanaPlan::teoriaKm)
                .map(km -> Math.round(km * 10) / 10.0).toList());
        assertEquals(List.of(SUBIDA, SUBIDA, SUBIDA, DESCARGA), plan.semanas().stream().map(SemanaPlan::tipo).toList());
        // En la BASE la calidad no progresa: sin avisos de balance, el nivel es el mismo en las subidas
        assertTrue(plan.avisos().stream().noneMatch(a -> a.contains("balance")), plan.avisos().toString());
        int n1 = nivelCalidad(plan.semanas().get(0));
        assertEquals(n1, nivelCalidad(plan.semanas().get(1)));
        // Semana 3: la descarga del par no puede subir su calidad y el balance del par mueve esta (hasta 2 niveles)
        assertTrue(Math.abs(nivelCalidad(plan.semanas().get(2)) - n1) <= 2, "semana 3");
        assertTrue(nivelCalidad(plan.semanas().get(3)) <= n1);
    }

    @Test
    void enLaBaseElBalanceNoSubeLaCalidadSobreElArranque() {
        // Niveles de arranque con los ritmos de prueba: maratón nivel 2 (3 días) Tempo 5 y Final rápido 5; 10K nivel 2
        // (6 días) Series cortas 1 y Final rápido 2. El balance puede bajarlos pero no subirlos.
        noPasaDelArranque(generar(MARATON, 2, 3, new BloquePrograma(BASE, 5), new BloquePrograma(BASE, 4)),
                java.util.Map.of(TEMPO, 5, FINAL_RAPIDO, 5));
        noPasaDelArranque(generar(K10, 2, 6, new BloquePrograma(BASE, 5), new BloquePrograma(BASE, 4)),
                java.util.Map.of(SERIES_CORTAS, 1, FINAL_RAPIDO, 2));
    }

    private static void noPasaDelArranque(PlanGenerado plan, java.util.Map<TipoSalida, Integer> arranque) {
        for (SemanaPlan s : plan.semanas()) {
            if (s.tipo() != SUBIDA) continue;
            for (SesionGenerada x : s.sesiones()) {
                if (x.dia().rol() != CALIDAD) continue;
                assertTrue(x.salida().nivel() <= arranque.get(x.salida().tipo()),
                        "semana " + s.semana().numero() + ": " + x.salida().tipo() + " " + x.salida().nivel());
            }
        }
    }

    @Test
    void picoSubeLaCalidadYBajaEnLaDescarga() {
        PlanGenerado plan = generar(K5, 3, 4, new BloquePrograma(PICO, 4));
        List<SemanaPlan> ss = plan.semanas();
        assertTrue(nivelCalidad(ss.get(0)) <= nivelCalidad(ss.get(1)), "1 → 2");
        assertTrue(nivelCalidad(ss.get(1)) <= nivelCalidad(ss.get(2)), "2 → 3");
        assertEquals(DESCARGA, ss.get(3).tipo());
        assertTrue(nivelCalidad(ss.get(3)) < nivelCalidad(ss.get(2)), "la descarga baja la calidad");
        double techo = t.multiplicadores().get(K5).get(3).de(PICO) * Tablas.km(K5);
        // Sin historia la semana 1 arranca al 85 % del techo, como la BASE; después sube de a 10 % hasta el techo
        assertEquals(0.85 * techo, ss.get(0).teoriaKm(), 1e-9);
        assertEquals(1.1 * 0.85 * techo, ss.get(1).teoriaKm(), 1e-9);
        assertEquals(techo, ss.get(2).teoriaKm(), 1e-9);
    }

    @Test
    void cuentaHeredadaEmpiezaConDescarga() {
        PlanGenerado plan = GeneradorPlan.generar(7, new Parametros(K5, 1, 3, INICIO,
                List.of(new BloquePrograma(BASE, 4))), t, RitmosPrueba.ejemplo(), SPEEDSTER,
                new Escalon.CuentaInicial(3, 19));
        SemanaPlan s1 = plan.semanas().get(0);
        assertEquals(DESCARGA, s1.tipo());
        assertEquals(15.2, s1.teoriaKm(), 1e-9);
        assertTrue(plan.avisos().contains("Semana 1: es de descarga porque venías de 3 semanas subiendo."),
                plan.avisos().toString());
    }

    @Test
    void idsPorDia() {
        PlanGenerado plan = generar(K5, 3, 3, new BloquePrograma(BASE, 3));
        assertEquals("c7-s1-d1", plan.semanas().get(0).sesiones().get(0).id());
        assertEquals("c7-s3-d3", plan.semanas().get(2).sesiones().get(2).id());
    }

    @Test
    void ritmosViejosAvisan() {
        var viejos = RitmosPrueba.ejemplo();
        viejos = new com.running.model.RitmosMcMillan(viejos.entrenamiento(), viejos.speed(), viejos.sprint(),
                viejos.origen(), viejos.objetivo(), INICIO.minusDays(60));
        PlanGenerado plan = GeneradorPlan.generar(7, new Parametros(K5, 3, 3, INICIO,
                List.of(new BloquePrograma(BASE, 1))), t, viejos, SPEEDSTER);
        assertTrue(plan.avisos().contains("Tus ritmos de McMillan tienen más de 8 semanas: conviene actualizarlos."));
    }

    @Test
    void siUnaCalidadNoLlegaAlBalanceSePasaAOtraDeLaFase() {
        // 5K, 3 días: a la primera calidad del tramo le toca Final rápido, que tiene como mucho 15' en Z3 y deja el par
        // lejos del rango: se usa Intervalos cortos. Como en la BASE la calidad no sube del arranque, el par lleva dos.
        PlanGenerado plan = generar(K5, 3, 3, new BloquePrograma(BASE, 4));
        assertEquals(SERIES_CORTAS, plan.semanas().get(0).sesiones().get(0).salida().tipo());
        assertEquals(SERIES_CORTAS, plan.semanas().get(1).sesiones().get(0).salida().tipo());
        Rango r = t.balance().get(BASE);
        for (int i = 0; i < 4; i += 2) {
            double b = balance(plan.semanas().subList(i, i + 2));
            assertTrue(b >= r.min() - 1e-9 && b <= r.max() + 1e-9, "par " + (i + 1) + " " + b);
        }
        assertTrue(plan.avisos().stream().noneMatch(x -> x.startsWith("Semana")), plan.avisos().toString());
    }

    private static long calidades(SemanaPlan s) {
        return s.sesiones().stream().filter(x -> x.dia().rol() == CALIDAD).count();
    }

    /** Balance de una ventana: minutos suaves sobre minutos totales de sus semanas. */
    private static double balance(List<SemanaPlan> ventana) {
        double minutos = 0;
        double baja = 0;
        for (SemanaPlan s : ventana) {
            for (SesionGenerada x : s.sesiones()) {
                minutos += x.salida().minutos();
                baja += x.salida().minutosBaja();
            }
        }
        return baja / minutos;
    }

    @Test
    void dosDiasUnaCalidadPorPar() {
        // Cada par lleva 1 o 2 calidades según el balance; si lleva una, va en la segunda semana. En la BASE la calidad
        // no sube del arranque, así que con una sola los pares quedan fuera de rango y llevan dos.
        PlanGenerado plan = generar(K5, 1, 2, new BloquePrograma(BASE, 4));
        List<SemanaPlan> ss = plan.semanas();
        for (int i = 0; i < 4; i += 2) {
            assertEquals(1, calidades(ss.get(i + 1)), "par " + (i + 1));
            assertEquals(2, calidades(ss.get(i)) + calidades(ss.get(i + 1)), "par " + (i + 1));
        }
        assertEquals(DESCARGA, ss.get(3).tipo());
        assertTrue(plan.avisos().stream().noneMatch(a -> a.contains("balance")), plan.avisos().toString());
    }

    @Test
    void tresDiasBalanceDeCadaParEnRango() {
        PlanGenerado plan = generar(K5, 1, 3, new BloquePrograma(BASE, 4));
        List<SemanaPlan> ss = plan.semanas();
        for (int i = 0; i < 4; i += 2) {
            List<SemanaPlan> par = ss.subList(i, i + 2);
            double b = balance(par);
            assertTrue(b >= 0.83 - 1e-9 && b <= 0.87 + 1e-9, "par " + (i + 1) + ": " + b);
            long n = calidades(par.get(0)) + calidades(par.get(1));
            assertTrue(n == 1 || n == 2, "par " + (i + 1) + ": " + n + " calidades");
        }
        assertTrue(plan.avisos().stream().noneMatch(a -> a.contains("balance")), plan.avisos().toString());
    }

    @Test
    void cuatroDiasSigueSemanal() {
        for (SemanaPlan s : generar(K5, 1, 4, new BloquePrograma(BASE, 4), new BloquePrograma(PICO, 2)).semanas()) {
            assertEquals(CALIDAD, roles(s).get(0), "semana " + s.semana().numero());
            assertTrue(calidades(s) >= 1, "semana " + s.semana().numero());
        }
    }

    @Test
    void dosDiasLaDescargaNoSubeLaCalidadNiSePasaDeKm() {
        List<SemanaPlan> ss = generar(K5, 1, 2, new BloquePrograma(BASE, 5), new BloquePrograma(PICO, 5)).semanas();
        double kmUltimaSubida = -1;
        for (SemanaPlan s : ss) {
            String n = "semana " + s.semana().numero();
            assertTrue(s.planillaKm() <= s.teoriaKm() + 1.5 + 1e-9, n + ": " + s.planillaKm() + " de " + s.teoriaKm());
            if (calidades(s) == 0) continue;
            double km = s.sesiones().stream().filter(x -> x.dia().rol() == CALIDAD).findFirst().orElseThrow()
                    .salida().km();
            if (s.tipo() == SUBIDA) kmUltimaSubida = km;
            if (s.tipo() == DESCARGA && kmUltimaSubida > 0) assertTrue(km <= kmUltimaSubida + 1e-9, n + ": " + km);
        }
    }
}
