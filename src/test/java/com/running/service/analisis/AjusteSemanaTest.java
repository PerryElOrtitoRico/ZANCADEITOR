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
    void hizoPoco_bajaHastaLoHechoMasDiezPorCiento() {
        PlanGenerado plan = base();
        SemanaPlan s1 = plan.semanas().get(0);
        for (SesionGenerada s : s1.sesiones()) hacer(s1, s, 0.6, null);
        AjusteSemana.Propuesta p = proponer(plan, HOY).orElseThrow();
        assertEquals(1, p.semanaEvaluada());
        assertEquals(2, p.semanaObjetivo());
        double objetivo = Math.max(0.7, Math.min(1, s1.planillaKm() * 0.6 * 1.1 / p.kmAntes())) * p.kmAntes();
        assertTrue(p.kmDespues() < p.kmAntes());
        assertEquals(objetivo, p.kmDespues(), 3.0);
        assertTrue(p.motivo().startsWith("Semana 1: hiciste"), p.motivo());
        soloRodajesYLarga(p);
    }

    @Test
    void hizoMuyPoco_noBajaMasDelPiso() {
        PlanGenerado plan = base();
        SemanaPlan s1 = plan.semanas().get(0);
        hacer(s1, s1.sesiones().get(0), 0.3, null);
        AjusteSemana.Propuesta p = proponer(plan, HOY).orElseThrow();
        assertEquals(0.7 * p.kmAntes(), p.kmDespues(), 3.0);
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
    void destruidoDosVeces_bajaQuincePorCiento() {
        PlanGenerado plan = base();
        SemanaPlan s1 = plan.semanas().get(0);
        hacerSemana(s1, 3);
        anotaciones.put(s1.sesiones().get(0).id(), new AnotacionSesion(s1.sesiones().get(0).id(), null, 1, null));
        anotaciones.put(s1.sesiones().get(1).id(), new AnotacionSesion(s1.sesiones().get(1).id(), 2, null, null));
        AjusteSemana.Propuesta p = proponer(plan, HOY).orElseThrow();
        assertEquals(0.85 * p.kmAntes(), p.kmDespues(), 3.0);
        assertTrue(p.motivo().contains("destruido 2 veces"), p.motivo());
        soloRodajesYLarga(p);
    }

    @Test
    void hizoPocoYDestruido_ganaElMenor() {
        PlanGenerado plan = base();
        SemanaPlan s1 = plan.semanas().get(0);
        hacer(s1, s1.sesiones().get(0), 1, 1);
        hacer(s1, s1.sesiones().get(1), 0.2, 2);
        AjusteSemana.Propuesta p = proponer(plan, HOY).orElseThrow();
        assertTrue(p.motivo().contains("hiciste"), p.motivo());
        assertEquals(0.7 * p.kmAntes(), p.kmDespues(), 3.0);
    }

    @Test
    void cumplioYTerminoBien_subeCincoPorCiento() {
        PlanGenerado plan = base();
        hacerSemana(plan.semanas().get(0), 4);
        AjusteSemana.Propuesta p = proponer(plan, HOY).orElseThrow();
        assertTrue(p.kmDespues() > p.kmAntes(), p.kmAntes() + " → " + p.kmDespues());
        assertTrue(AjusteSemana.texto(p).contains("Propongo subir la semana 2"), AjusteSemana.texto(p));
        soloRodajesYLarga(p);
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
