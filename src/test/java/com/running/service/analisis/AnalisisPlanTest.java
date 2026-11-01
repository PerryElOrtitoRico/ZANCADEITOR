package com.running.service.analisis;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.running.model.Zona;
import com.running.model.Zonas;
import com.running.registro.BloquePlan;
import com.running.registro.PlanArchivo;
import com.running.registro.RegistroArchivo;
import com.running.registro.SalidaRegistro;
import com.running.registro.SesionPlan;
import java.util.List;
import org.junit.jupiter.api.Test;

class AnalisisPlanTest {

    private static final List<Zona> ZONAS = Zonas.desdeFcu(170); // Z1 128-136, Z2 138-151, Z3 163-170

    private static PlanArchivo plan(SesionPlan... sesiones) {
        return new PlanArchivo(PlanArchivo.FORMATO, PlanArchivo.VERSION, 1, "Prueba", List.of(), List.of(sesiones));
    }

    private static SesionPlan sesion(String id, String fecha, String tipo, double minutos, BloquePlan... bloques) {
        return new SesionPlan(id, fecha, tipo, 1, "BASE", minutos, List.of(bloques));
    }

    private static BloquePlan bloque(int zona, double minutos) {
        return new BloquePlan(zona, minutos, null, 1, null, null);
    }

    private static SalidaRegistro salida(String id, String idPlan, String fecha, int segundos, int metros, Integer fc) {
        return new SalidaRegistro(id, idPlan, fecha + "T08:00:00", segundos, metros, fc, null, null, null, null,
                "manual", null);
    }

    private static RegistroArchivo registro(SalidaRegistro... salidas) {
        return new RegistroArchivo(RegistroArchivo.FORMATO, RegistroArchivo.VERSION, List.of(salidas));
    }

    private static ResumenSemana unica(PlanArchivo plan, RegistroArchivo registro) {
        List<ResumenSemana> r = AnalisisPlan.resumir(plan, registro, ZONAS);
        assertEquals(1, r.size());
        return r.get(0);
    }

    private static final SesionPlan TEMPO = sesion("c1-s1-2026-11-03", "2026-11-03", "TEMPO", 30,
            bloque(2, 15), bloque(3, 15));

    @Test
    void vinculada_tempo() {
        ResumenSemana r = unica(plan(TEMPO), registro(salida("a", TEMPO.id(), "2026-11-03", 1800, 5000, 150)));
        assertEquals(1, r.semana());
        assertEquals(30, r.planilla(), 1e-9);
        assertEquals(30, r.hecho(), 1e-9);
        assertEquals(5, r.kmHechos(), 1e-9);
        assertEquals(1.0, r.cumplimiento(), 1e-9);
        assertEquals(0.5, r.balanceEstimado(), 1e-9);
    }

    @Test
    void vinculada_seriesCuentanEnterasComoNoBajas() {
        SesionPlan series = sesion("c1-s1-2026-11-03", "2026-11-03", "SERIES_CORTAS", 30,
                bloque(2, 10), new BloquePlan(4, 3.0, null, 4, 1, 2.0));
        ResumenSemana r = unica(plan(series), registro(salida("a", series.id(), "2026-11-03", 1800, 5000, 150)));
        // 10 min en Z2 de 30 totales; las series (con sus pausas) no son bajas
        assertEquals(10.0 / 30.0, r.balanceEstimado(), 1e-9);
    }

    @Test
    void extra_porFc() {
        SesionPlan base = sesion("c1-s1-2026-11-03", "2026-11-03", "FUNDACION", 40, bloque(2, 40));
        assertEquals(1.0, unica(plan(base), registro(salida("e", null, "2026-11-04", 1800, 4000, 140))).balanceEstimado(), 1e-9);
        // Hueco 152-162: 154 queda más cerca de Z2 (151) y 160 de Z3 (163)
        assertEquals(1.0, unica(plan(base), registro(salida("e", null, "2026-11-04", 1800, 4000, 154))).balanceEstimado(), 1e-9);
        assertEquals(0.0, unica(plan(base), registro(salida("e", null, "2026-11-04", 1800, 4000, 160))).balanceEstimado(), 1e-9);
    }

    @Test
    void sinFc_excluida() {
        ResumenSemana r = unica(plan(TEMPO), registro(
                salida("a", TEMPO.id(), "2026-11-03", 1800, 5000, 150),
                salida("e", null, "2026-11-04", 1800, 4000, null)));
        assertEquals(60, r.hecho(), 1e-9); // el tiempo cuenta como hecho
        assertEquals(0.5, r.balanceEstimado(), 1e-9); // pero no entra en el balance
    }

    @Test
    void carrera_noCuenta() {
        SesionPlan carrera = sesion("c1-s1-2026-11-08", "2026-11-08", "CARRERA", 0);
        ResumenSemana r = unica(plan(TEMPO, carrera), registro(
                salida("a", TEMPO.id(), "2026-11-03", 1800, 5000, 150),
                salida("c", carrera.id(), "2026-11-08", 3000, 10000, 170)));
        assertEquals(30, r.hecho(), 1e-9);
        assertEquals(15, r.kmHechos(), 1e-9);
        assertEquals(0.5, r.balanceEstimado(), 1e-9);
    }

    @Test
    void vinculadaSinBloques_fueraDelBalance() {
        SesionPlan vacia = sesion("c1-s1-2026-11-05", "2026-11-05", "FUNDACION", 30);
        ResumenSemana r = unica(plan(TEMPO, vacia), registro(
                salida("a", TEMPO.id(), "2026-11-03", 1800, 5000, 150),
                salida("v", vacia.id(), "2026-11-05", 1800, 5000, 150)));
        assertEquals(60, r.hecho(), 1e-9);
        assertEquals(0.5, r.balanceEstimado(), 1e-9);
    }

    @Test
    void huerfana_seTrataComoExtra() {
        // idPlan de una sesión que el plan regenerado ya no tiene
        ResumenSemana r = unica(plan(TEMPO), registro(
                salida("h", "c1-s1-2026-11-04", "2026-11-04", 1800, 4000, 140)));
        assertEquals(30, r.hecho(), 1e-9);
        assertEquals(1.0, r.balanceEstimado(), 1e-9);
    }

    @Test
    void sinPlanillaCumplimientoCero() {
        SesionPlan carrera = sesion("c1-s1-2026-11-08", "2026-11-08", "CARRERA", 0);
        ResumenSemana r = unica(plan(carrera), registro(salida("e", null, "2026-11-04", 1800, 4000, 140)));
        assertEquals(0, r.planilla(), 1e-9);
        assertEquals(0, r.cumplimiento(), 1e-9);
    }

    @Test
    void idPlanQueElPlanYaNoTiene_cuentaComoExtraEnLaSemanaDeSuFecha() {
        // plan regenerado: el id viejo no existe, la salida cae por fecha (2026-11-04 es de la semana 1)
        ResumenSemana r = unica(plan(TEMPO), registro(salida("a", "c1-s1-2020-01-01", "2026-11-04", 1200, 4000, 150)));
        assertEquals(20, r.hecho(), 1e-9);
        assertEquals(4, r.kmHechos(), 1e-9);
        assertEquals(1.0, r.balanceEstimado(), 1e-9); // extra con FC en Z2
    }

    @Test
    void lasBorradasNoCuentan() {
        SalidaRegistro borrada = new SalidaRegistro("b", TEMPO.id(), "2026-11-03T08:00:00", 1800, 5000, 150, null, null,
                null, null, "manual", null, true);
        ResumenSemana r = unica(plan(TEMPO), registro(borrada));
        assertEquals(0, r.hecho(), 1e-9);
        assertEquals(0, r.kmHechos(), 1e-9);
        assertEquals(0, AnalisisPlan.analizar(plan(TEMPO), registro(borrada), ZONAS).fueraDelPlan().salidas());
    }

    @Test
    void salidaFueraDeLasSemanasDelPlan_vaAFueraDelPlan() {
        AnalisisPlan.Analisis a = AnalisisPlan.analizar(plan(TEMPO), registro(
                salida("a", TEMPO.id(), "2026-11-03", 1800, 5000, 150),
                salida("f", null, "2026-12-15", 1200, 3000, 150)), ZONAS);
        assertEquals(30, a.semanas().get(0).hecho(), 1e-9);
        assertEquals(1, a.fueraDelPlan().salidas());
        assertEquals(20, a.fueraDelPlan().minutos(), 1e-9);
        assertEquals(3, a.fueraDelPlan().km(), 1e-9);
    }

    @Test
    void unaFilaPorCadaSemana_tambienLasQueNoTienenSesiones() {
        SesionPlan s1 = new SesionPlan("a", "2026-11-03", "FUNDACION", 1, "BASE", 30, List.of(bloque(2, 30)));
        SesionPlan s3 = new SesionPlan("b", "2026-11-17", "FUNDACION", 3, "BASE", 30, List.of(bloque(2, 30)));

        List<ResumenSemana> r = AnalisisPlan.resumir(plan(s1, s3), registro(
                salida("x", null, "2026-11-10", 1200, 3000, 140)), ZONAS);

        assertEquals(List.of(1, 2, 3), r.stream().map(ResumenSemana::semana).toList());
        assertEquals(0, r.get(1).planilla(), 1e-9);
        assertEquals(20, r.get(1).hecho(), 1e-9); // la extra del martes de la semana 2 cuenta ahí
    }
}
