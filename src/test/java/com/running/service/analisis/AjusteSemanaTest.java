package com.running.service.analisis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.model.BloquePrograma;
import com.running.model.Distancia;
import com.running.model.Fase;
import com.running.model.Parametros;
import com.running.model.PerfilVelocidad;
import com.running.model.PlanGenerado;
import com.running.model.SemanaPlan;
import com.running.model.SesionGenerada;
import com.running.registro.AnotacionSesion;
import com.running.registro.SalidaRegistro;
import com.running.service.calculo.GeneradorPlan;
import com.running.service.calculo.RolDia;
import com.running.service.calculo.Tablas;
import com.running.service.ritmos.RitmosPrueba;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AjusteSemanaTest {

    private static final LocalDate INICIO = LocalDate.of(2026, 11, 30);
    /** El martes de la semana 2: la semana 1 ya terminó. */
    private static final LocalDate HOY = LocalDate.of(2026, 12, 8);
    private final Tablas t = Tablas.originales();

    private PlanGenerado plan(BloquePrograma... bloques) {
        return GeneradorPlan.generar(7, new Parametros(Distancia.K10, 1, 4, INICIO, List.of(bloques)), t,
                RitmosPrueba.ejemplo(), PerfilVelocidad.SPEEDSTER);
    }

    private PlanGenerado plan5k(BloquePrograma... bloques) {
        return GeneradorPlan.generar(7, new Parametros(Distancia.K5, 1, 3, INICIO, List.of(bloques)), t,
                RitmosPrueba.ejemplo(), PerfilVelocidad.SPEEDSTER);
    }

    private PlanGenerado base() {
        return plan(new BloquePrograma(Fase.BASE, 3));
    }

    private final List<SalidaRegistro> salidas = new ArrayList<>();
    private final Map<String, AnotacionSesion> anotaciones = new HashMap<>();

    /** Hace la sesión con una fracción de sus km, el día de su semana; {@code termine} puede ser null. */
    private void hacer(SemanaPlan semana, SesionGenerada s, double fraccion, Integer termine) {
        String fecha = semana.semana().lunes().plusDays(s.dia().numero() - 1L).toString();
        int metros = (int) Math.round(s.salida().km() * 1000 * fraccion);
        salidas.add(new SalidaRegistro("h" + salidas.size(), s.id(), fecha + "T08:00:00",
                (int) (s.salida().minutos() * 60 * fraccion), metros, null, null, null, termine, null, "manual", null));
    }

    private void hacerSemana(SemanaPlan semana, Integer termine) {
        for (SesionGenerada s : semana.sesiones()) hacer(semana, s, 1, termine);
    }

    private Optional<AjusteSemana.Propuesta> proponer(PlanGenerado plan, LocalDate hoy) {
        ProgresoCiclo.Datos datos = ProgresoCiclo.calcular(7, plan, salidas, hoy);
        return AjusteSemana.proponer(plan, datos, anotaciones, hoy, t, RitmosPrueba.ejemplo(), PerfilVelocidad.SPEEDSTER);
    }

    private static void soloRodajesYLarga(AjusteSemana.Propuesta p) {
        for (SesionGenerada s : p.cambios()) {
            assertTrue(s.dia().rol() == RolDia.RODAJE || s.dia().rol() == RolDia.LARGA, s.id());
        }
    }

    @Test
    void sinSemanaTerminada_noPropone() {
        PlanGenerado plan = base();
        assertTrue(proponer(plan, INICIO.plusDays(3)).isEmpty());
    }

    @Test
    void ultimaSemanaTerminada_noPropone() {
        PlanGenerado plan = base();
        assertTrue(proponer(plan, INICIO.plusWeeks(5)).isEmpty());
    }

    @Test
    void hizoPoco_repiteYCorre() {
        PlanGenerado plan = base();
        SemanaPlan s1 = plan.semanas().get(0);
        for (SesionGenerada s : s1.sesiones()) hacer(s1, s, 0.6, null);
        AjusteSemana.Propuesta p = proponer(plan, HOY).orElseThrow();
        assertEquals(1, p.semanaEvaluada());
        assertEquals(2, p.semanaObjetivo());
        assertTrue(p.kmDespues() < p.kmAntes());
        assertEquals(s1.planillaKm(), p.kmDespues(), 3.0);
        assertTrue(p.motivo().startsWith("Semana 1: hiciste"), p.motivo());
        soloRodajesYLarga(p);
    }

    @Test
    void destruidoRepiteYCorre() {
        PlanGenerado plan = plan5k(new BloquePrograma(Fase.BASE, 4));
        List<SemanaPlan> w = plan.semanas();
        SemanaPlan s1 = w.get(0);
        hacerSemana(s1, 3);
        anotaciones.put(s1.sesiones().get(0).id(), new AnotacionSesion(s1.sesiones().get(0).id(), null, 1, null));
        anotaciones.put(s1.sesiones().get(1).id(), new AnotacionSesion(s1.sesiones().get(1).id(), 2, null, null));
        AjusteSemana.Propuesta p = proponer(plan, HOY).orElseThrow();
        assertEquals(s1.planillaKm(), p.kmDespues(), 1.0);
        assertTrue(p.motivo().contains("destruido 2 veces"), p.motivo());
        Map<String, Double> km = new HashMap<>();
        for (SesionGenerada s : p.cambios()) km.put(s.id(), s.salida().km());
        double[] nuevo = new double[4];
        for (int i = 1; i < 4; i++) {
            double tot = 0;
            for (SesionGenerada s : w.get(i).sesiones()) tot += km.getOrDefault(s.id(), s.salida().km());
            nuevo[i] = tot;
        }
        assertEquals(w.get(1).planillaKm(), nuevo[2], 1.5);
        assertEquals(0.8 * nuevo[2], nuevo[3], 1.5);
    }

    @Test
    void cortaNoPropone() {
        PlanGenerado plan = base();
        hacerSemana(plan.semanas().get(0), 4);
        assertTrue(proponer(plan, HOY).isEmpty());
    }

    @Test
    void objetivoDescargaNoPropone() {
        PlanGenerado plan = plan5k(new BloquePrograma(Fase.BASE, 4));
        SemanaPlan s3 = plan.semanas().get(2);
        for (SesionGenerada s : s3.sesiones()) hacer(s3, s, 0.3, null);
        assertTrue(proponer(plan, INICIO.plusWeeks(3).plusDays(1)).isEmpty());
    }

    @Test
    void loYaHechoDeLaSemanaObjetivoNoCambia() {
        PlanGenerado plan = base();
        SemanaPlan s1 = plan.semanas().get(0);
        SemanaPlan s2 = plan.semanas().get(1);
        hacer(s1, s1.sesiones().get(0), 0.5, null);
        SesionGenerada rodaje = s2.sesiones().stream().filter(s -> s.dia().rol() == RolDia.RODAJE).findFirst()
                .orElseThrow();
        hacer(s2, rodaje, 1, null);
        AjusteSemana.Propuesta p = proponer(plan, HOY).orElseThrow();
        assertTrue(p.cambios().stream().noneMatch(s -> s.id().equals(rodaje.id())));
    }

    @Test
    void sinAjustablesPendientes_noPropone() {
        PlanGenerado plan = base();
        SemanaPlan s1 = plan.semanas().get(0);
        SemanaPlan s2 = plan.semanas().get(1);
        hacer(s1, s1.sesiones().get(0), 0.5, null);
        for (SesionGenerada s : s2.sesiones()) {
            if (s.dia().rol() != RolDia.CALIDAD) hacer(s2, s, 1, null);
        }
        assertTrue(proponer(plan, HOY).isEmpty());
    }

    @Test
    void cumplioYTerminoBien_enTaperNoSube() {
        PlanGenerado plan = plan(new BloquePrograma(Fase.BASE, 1), new BloquePrograma(Fase.TAPER, 1));
        hacerSemana(plan.semanas().get(0), 5);
        assertTrue(proponer(plan, HOY).isEmpty());
    }

    @Test
    void unaSolaCansada_noSubeNiBaja() {
        PlanGenerado plan = base();
        SemanaPlan s1 = plan.semanas().get(0);
        hacerSemana(s1, 4);
        anotaciones.put(s1.sesiones().get(0).id(), new AnotacionSesion(s1.sesiones().get(0).id(), null, 2, null));
        assertTrue(proponer(plan, HOY).isEmpty());
    }

    @Test
    void cumplioSinDecirComoTermino_noSube() {
        PlanGenerado plan = base();
        hacerSemana(plan.semanas().get(0), null);
        assertTrue(proponer(plan, HOY).isEmpty());
    }
}
