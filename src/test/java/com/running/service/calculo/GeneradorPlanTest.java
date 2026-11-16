package com.running.service.calculo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.model.Distancia;
import com.running.model.Fase;
import com.running.model.Parametros;
import com.running.model.PlanGenerado;
import com.running.model.SemanaPlan;
import com.running.model.SesionGenerada;
import com.running.model.TipoSalida;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class GeneradorPlanTest {

    private final Tablas t = Tablas.originales();
    // Lunes.
    private static final LocalDate HOY = LocalDate.of(2026, 11, 2);

    /** Carrera el domingo de la última semana de un ciclo de {@code semanas} semanas. */
    private static Parametros params(Distancia d, int nivel, int dias, int semanas) {
        return new Parametros(d, HOY.plusWeeks(semanas - 1L).plusDays(6), nivel, dias, 170, HOY);
    }

    private static int semanasNormales(Tablas t, Distancia d, int nivel) {
        NivelPlan n = t.planes().get(d).niveles().get(nivel);
        return n.base() + n.pico() + n.taper();
    }

    private static boolean esDuro(TipoSalida tipo) {
        return switch (tipo) {
            case FARTLEK, CUESTAS, SERIES_CORTAS, SERIES_LARGAS, SERIES_MIXTAS, TEMPO, FINAL_RAPIDO, CRUCERO -> true;
            default -> false;
        };
    }

    /** Carrera {@code desplazamiento} días después del lunes de la última semana de un ciclo normal. */
    private static Parametros paramsCarrera(Distancia d, int nivel, int dias, int semanas, int desplazamiento) {
        return new Parametros(d, HOY.plusWeeks(semanas - 1L).plusDays(desplazamiento), nivel, dias, 170, HOY);
    }

    @Test
    void matrizCompleta() {
        for (Distancia d : Distancia.values()) {
            for (int nivel = 1; nivel <= 3; nivel++) {
                for (int dias = 2; dias <= 7; dias++) {
                    for (int dow = 0; dow < 7; dow++) {
                        String clave = d + " n" + nivel + " " + dias + "d carrera+" + dow;
                        PlanGenerado plan = GeneradorPlan.generar(1,
                                paramsCarrera(d, nivel, dias, semanasNormales(t, d, nivel), dow), t, null);

                        for (SemanaPlan s : plan.semanas()) {
                            List<SesionGenerada> ses = s.sesiones();
                            boolean soloCarrera = ses.stream().allMatch(x -> x.dia().carrera());
                            if (!soloCarrera) assertTrue(s.planilla() > 0, clave + " semana " + s.semana().numero());
                            for (int i = 1; i < ses.size(); i++) {
                                boolean consecutivos = ses.get(i - 1).dia().fecha().plusDays(1).equals(ses.get(i).dia().fecha());
                                assertFalse(consecutivos && esDuro(ses.get(i - 1).salida().tipo()) && esDuro(ses.get(i).salida().tipo()),
                                        clave + " semana " + s.semana().numero() + " duros seguidos");
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    void balancePico_conCincoDias() {
        for (Distancia d : Distancia.values()) {
            for (int nivel = 1; nivel <= 3; nivel++) {
                PlanGenerado plan = GeneradorPlan.generar(1, params(d, nivel, 5, semanasNormales(t, d, nivel)), t, null);
                for (SemanaPlan s : plan.semanas()) {
                    if (s.semana().fase() != Fase.PICO) continue;
                    boolean enRango = s.balanceBaja() >= 0.78 - 1e-9 && s.balanceBaja() <= 0.82 + 1e-9;
                    boolean hayAviso = plan.avisos().stream().anyMatch(a -> a.contains("Semana " + s.semana().numero() + ":"));
                    assertTrue(enRango || hayAviso, d + " n" + nivel + " semana " + s.semana().numero() + ": " + s.balanceBaja());
                }
            }
        }
    }

    @Test
    void progresion() {
        PlanGenerado plan = GeneradorPlan.generar(1, params(Distancia.K10, 2, 7, 12), t, null);

        int base = nivelDeCalidad(plan, 1);
        int pico = nivelDeCalidad(plan, 8);
        assertTrue(pico > base, "pico " + pico + " base " + base);
    }

    /** Suma de las repeticiones de las series (martes y viernes) de una semana. */
    private static int nivelDeCalidad(PlanGenerado plan, int semana) {
        return plan.semanas().get(semana - 1).sesiones().stream()
                .filter(s -> esDuro(s.salida().tipo()))
                .mapToInt(s -> s.salida().bloques().stream().mapToInt(b -> b.repeticiones()).sum())
                .sum();
    }

    @Test
    void idsYFormato() {
        PlanGenerado plan = GeneradorPlan.generar(7, params(Distancia.K5, 1, 7, 9), t, null);

        SesionGenerada primera = plan.semanas().get(0).sesiones().get(0);
        assertEquals("c7-s1-" + HOY, primera.id());
        assertEquals(9, plan.semanas().size());
    }

    @Test
    void domingoEsLarga_yEnPicoAlterna() {
        PlanGenerado plan = GeneradorPlan.generar(1, params(Distancia.MEDIA, 2, 7, 15), t, null);

        for (SemanaPlan s : plan.semanas()) {
            for (SesionGenerada ses : s.sesiones()) {
                if (ses.dia().fecha().getDayOfWeek() != DayOfWeek.SUNDAY || ses.dia().carrera()) continue;
                TipoSalida tipo = ses.salida().tipo();
                if (s.semana().fase() == Fase.PICO && !s.semana().recuperacion()) {
                    // Si el domingo no alcanza para la larga con velocidad o final rápido, queda LARGA simple.
                    assertTrue(tipo == TipoSalida.LARGA || tipo == TipoSalida.LARGA_VELOCIDAD
                            || tipo == TipoSalida.LARGA_FINAL_RAPIDO, "pico " + tipo);
                } else if (s.semana().fase() == Fase.TAPER) {
                    // Con larga propia, la del taper lleva juego de velocidad.
                    assertEquals(TipoSalida.LARGA_VELOCIDAD, tipo);
                } else {
                    assertEquals(TipoSalida.LARGA, tipo);
                }
            }
        }
        long velocidad = plan.semanas().stream().flatMap(s -> s.sesiones().stream())
                .filter(s -> s.salida().tipo() == TipoSalida.LARGA_VELOCIDAD).count();
        long finalRapido = plan.semanas().stream().flatMap(s -> s.sesiones().stream())
                .filter(s -> s.salida().tipo() == TipoSalida.LARGA_FINAL_RAPIDO).count();
        assertTrue(velocidad > 0 && finalRapido > 0);
    }

    @Test
    void diasNoDuros_fundacionORecuperacion() {
        PlanGenerado plan = GeneradorPlan.generar(1, params(Distancia.K10, 1, 7, 12), t, null);

        for (SemanaPlan s : plan.semanas()) {
            for (SesionGenerada ses : s.sesiones()) {
                if (ses.dia().duro() || ses.dia().largo() || ses.dia().carrera()) continue;
                TipoSalida esperado = ses.dia().minutos() < 30 ? TipoSalida.RECUPERACION : TipoSalida.FUNDACION;
                assertEquals(esperado, ses.salida().tipo());
            }
        }
    }

    @Test
    void semanaDeCarrera_soloMartesConCalidad() {
        PlanGenerado plan = GeneradorPlan.generar(1, params(Distancia.K10, 1, 7, 12), t, null);
        SemanaPlan ultima = plan.semanas().get(11);

        SesionGenerada carrera = ultima.sesiones().get(ultima.sesiones().size() - 1);
        assertEquals(TipoSalida.CARRERA, carrera.salida().tipo());
        assertEquals(0, carrera.salida().minutos(), 1e-9);
        assertEquals(0, carrera.salida().minutosBaja(), 1e-9);
        double suma = ultima.sesiones().stream().filter(s -> !s.dia().carrera()).mapToDouble(s -> s.salida().minutos()).sum();
        assertEquals(suma, ultima.planilla(), 1e-9);

        for (SesionGenerada s : ultima.sesiones()) {
            DayOfWeek dow = s.dia().fecha().getDayOfWeek();
            if (dow == DayOfWeek.TUESDAY) assertEquals(TipoSalida.FARTLEK, s.salida().tipo());
            if (dow == DayOfWeek.FRIDAY) assertFalse(esDuro(s.salida().tipo()), "viernes " + s.salida().tipo());
        }
    }

    @Test
    void diaPrevioALaCarrera_nuncaDuro() {
        Object[][] casos = {{Distancia.K10, 1, 2}, {Distancia.K10, 1, 5}, {Distancia.K10, 1, 7}, {Distancia.MEDIA, 1, 7}};
        for (Object[] caso : casos) {
            Distancia d = (Distancia) caso[0];
            int nivel = (int) caso[1];
            int dias = (int) caso[2];
            for (int dow = 0; dow < 7; dow++) {
                Parametros p = paramsCarrera(d, nivel, dias, semanasNormales(t, d, nivel), dow);
                PlanGenerado plan = GeneradorPlan.generar(1, p, t, null);
                String clave = d + " " + dias + "d carrera+" + dow;
                plan.semanas().stream().flatMap(x -> x.sesiones().stream())
                        .filter(x -> x.dia().fecha().plusDays(1).equals(p.carrera()))
                        .forEach(x -> {
                            TipoSalida tipo = x.salida().tipo();
                            assertTrue(tipo == TipoSalida.FUNDACION || tipo == TipoSalida.RECUPERACION,
                                    clave + ": el día previo es " + tipo);
                        });
            }
        }
    }

    @Test
    void martesConservaCalidad_conPocosDias() {
        // K5 n1 con 2 días: la semana de la carrera tiene FARTLEK.
        PlanGenerado plan = GeneradorPlan.generar(1, params(Distancia.K5, 1, 2, 9), t, null);
        SemanaPlan ultima = plan.semanas().get(8);
        assertTrue(ultima.sesiones().stream().anyMatch(x -> x.salida().tipo() == TipoSalida.FARTLEK));

        // Con 2 y 3 días toda semana con martes activo conserva calidad, salvo que sea el día previo a la carrera.
        for (Distancia d : Distancia.values()) {
            for (int nivel = 1; nivel <= 3; nivel++) {
                for (int dias = 2; dias <= 3; dias++) {
                    for (int dow = 0; dow < 7; dow++) {
                        Parametros p = paramsCarrera(d, nivel, dias, semanasNormales(t, d, nivel), dow);
                        for (SemanaPlan s : GeneradorPlan.generar(1, p, t, null).semanas()) {
                            for (SesionGenerada x : s.sesiones()) {
                                boolean martes = x.dia().fecha().getDayOfWeek() == DayOfWeek.TUESDAY;
                                boolean previo = x.dia().fecha().plusDays(1).equals(p.carrera());
                                if (martes && !x.dia().carrera() && !previo) {
                                    assertTrue(esDuro(x.salida().tipo()),
                                            d + " n" + nivel + " " + dias + "d carrera+" + dow + " semana "
                                                    + s.semana().numero() + ": martes " + x.salida().tipo());
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    void omitirDia_generaAviso() {
        PlanGenerado plan = GeneradorPlan.generar(1, params(Distancia.K5, 1, 7, 9), t, null);
        SemanaPlan s1 = plan.semanas().get(0);

        assertTrue(s1.sesiones().size() < 7, "sesiones " + s1.sesiones().size());
        String esperado = "Semana 1: " + s1.sesiones().size() + " sesiones en vez de 7";
        assertTrue(plan.avisos().stream().anyMatch(a -> a.startsWith(esperado)), plan.avisos().toString());
    }

    @Test
    void largaPropia_sigueLaTablaDelPlan() {
        // Media nivel 1: la tabla va de LARGA 1 a LARGA 6, también con pocos días por semana.
        for (int dias : new int[] {3, 4, 7}) {
            PlanGenerado plan = GeneradorPlan.generar(1, params(Distancia.MEDIA, 1, dias, 15), t, null);
            SesionGenerada primera = delDia(plan.semanas().get(0), DayOfWeek.SUNDAY);
            assertEquals(TipoSalida.LARGA, primera.salida().tipo(), dias + " días");
            assertEquals(1, primera.salida().nivel(), dias + " días");

            double larga6 = MenuSalidas.armar(TipoSalida.LARGA, 6, t, null).minutos();
            double maxima = plan.semanas().stream().map(x -> delDia(x, DayOfWeek.SUNDAY))
                    .filter(x -> x != null && !x.dia().carrera()).mapToDouble(x -> x.salida().minutos()).max().orElse(0);
            assertTrue(maxima >= larga6 * 0.85, dias + " días: larga máxima " + maxima + " vs " + larga6);

            // Semana 6 (recuperación): más corta que la 5.
            assertTrue(delDia(plan.semanas().get(5), DayOfWeek.SUNDAY).salida().minutos()
                    < delDia(plan.semanas().get(4), DayOfWeek.SUNDAY).salida().minutos(), dias + " días");
        }
    }

    @Test
    void sinLargaPropia_elDomingoRecibeSuParte() {
        // 10K nivel 1 no tiene larga propia (como en el libro): el domingo es una salida suave.
        PlanGenerado plan = GeneradorPlan.generar(1, params(Distancia.K10, 1, 4, 12), t, null);

        assertEquals(TipoSalida.FUNDACION, delDia(plan.semanas().get(0), DayOfWeek.SUNDAY).salida().tipo());
    }

    @Test
    void largaEnDiaNoDuro() {
        PlanGenerado plan = GeneradorPlan.generar(1, params(Distancia.MARATON, 3, 7, 18), t, null);
        boolean hay = plan.semanas().stream().flatMap(x -> x.sesiones().stream())
                .anyMatch(x -> !x.dia().largo() && !x.dia().duro() && x.salida().tipo() == TipoSalida.LARGA);
        assertTrue(hay);
    }

    @Test
    void domingoSinLarga_siElDiaEsCorto() {
        PlanGenerado plan = GeneradorPlan.generar(1, params(Distancia.K5, 1, 7, 9), t, null);
        SesionGenerada domingo = plan.semanas().get(0).sesiones().stream()
                .filter(x -> x.dia().largo()).findFirst().orElseThrow();

        assertEquals(TipoSalida.FUNDACION, domingo.salida().tipo());
    }

    @Test
    void martesASuave_conMuchosDias() {
        PlanGenerado plan = GeneradorPlan.generar(1, params(Distancia.K5, 1, 7, 9), t, null);
        SesionGenerada martes = plan.semanas().get(0).sesiones().stream()
                .filter(x -> x.dia().fecha().getDayOfWeek() == DayOfWeek.TUESDAY).findFirst().orElseThrow();

        assertFalse(esDuro(martes.salida().tipo()), "martes " + martes.salida().tipo());
    }

    @Test
    void calidad_subeDeAPocoDentroDeLaFase() {
        for (Distancia d : Distancia.values()) {
            for (int nivel = 1; nivel <= 3; nivel++) {
                for (int dias : new int[] {3, 5, 7}) {
                    PlanGenerado plan = GeneradorPlan.generar(1, params(d, nivel, dias, semanasNormales(t, d, nivel)), t, null);
                    for (DayOfWeek dow : new DayOfWeek[] {DayOfWeek.TUESDAY, DayOfWeek.FRIDAY}) {
                        SemanaPlan previa = null;
                        for (SemanaPlan s : plan.semanas()) {
                            SesionGenerada hoy = delDia(s, dow);
                            SesionGenerada antes = previa == null ? null : delDia(previa, dow);
                            boolean conRecuperacion = s.semana().recuperacion()
                                    || (previa != null && previa.semana().recuperacion());
                            previa = s;
                            if (conRecuperacion || hoy == null || antes == null || hoy.salida().tipo() != antes.salida().tipo()
                                    || !esDuro(hoy.salida().tipo()) || s.semana().fase() != plan.semanas()
                                            .get(s.semana().numero() - 2).semana().fase()) continue;
                            // Un nivel por la progresión más lo que mueva el ajuste de balance: nunca un salto grande.
                            int salto = hoy.salida().nivel() - antes.salida().nivel();
                            assertTrue(salto <= 3, d + " n" + nivel + " " + dias + "d " + dow + " semana "
                                    + s.semana().numero() + ": la calidad saltó " + salto + " niveles");
                        }
                    }
                }
            }
        }
    }

    @Test
    void calidad_arrancaLaFaseAMitadDelTope() {
        // 10K nivel 2 con 5 días: antes la primera semana del pico caía en series largas nivel 7.
        PlanGenerado plan = GeneradorPlan.generar(1, params(Distancia.K10, 2, 5, 12), t, null);
        SesionGenerada martes = delDia(plan.semanas().get(6), DayOfWeek.TUESDAY);

        assertEquals(TipoSalida.SERIES_LARGAS, martes.salida().tipo());
        assertTrue(martes.salida().nivel() <= 5, "nivel " + martes.salida().nivel());
    }

    private static SesionGenerada delDia(SemanaPlan s, DayOfWeek dow) {
        return s.sesiones().stream().filter(x -> x.dia().fecha().getDayOfWeek() == dow).findFirst().orElse(null);
    }

    private static SesionGenerada sesionDelDia(PlanGenerado plan, LocalDate fecha) {
        return plan.semanas().stream().flatMap(s -> s.sesiones().stream())
                .filter(s -> s.dia().fecha().equals(fecha)).findFirst().orElseThrow();
    }

    @Test
    void carreraLunes_semanaSinMinutos() {
        Parametros p = new Parametros(Distancia.K10, HOY.plusWeeks(11), 1, 7, 170, HOY);
        PlanGenerado plan = GeneradorPlan.generar(1, p, t, null);
        SemanaPlan ultima = plan.semanas().get(plan.semanas().size() - 1);

        assertEquals(1, ultima.sesiones().size());
        assertEquals(0, ultima.planilla(), 1e-9);
        assertEquals(0, ultima.balanceBaja(), 1e-9);
        assertTrue(plan.avisos().stream().noneMatch(a -> a.contains("Semana " + ultima.semana().numero() + ":")));
    }

    @Test
    void pocosDias_noAvisaPorBalance() {
        PlanGenerado plan = GeneradorPlan.generar(1, params(Distancia.MARATON, 3, 2, 18), t, null);

        assertTrue(plan.avisos().stream().noneMatch(a -> a.contains("balance")), plan.avisos().toString());
    }

    @Test
    void conRitmo_distintoDeSinRitmo() {
        PlanGenerado sin = GeneradorPlan.generar(1, params(Distancia.MEDIA, 2, 7, 15), t, null);
        PlanGenerado con = GeneradorPlan.generar(1, params(Distancia.MEDIA, 2, 7, 15), t, 300);

        assertNotEquals(sin.semanas().get(5).planilla(), con.semanas().get(5).planilla());
    }
}
