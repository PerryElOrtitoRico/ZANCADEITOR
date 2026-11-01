package com.running.service.analisis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.model.Distancia;
import com.running.model.Parametros;
import com.running.model.PlanGenerado;
import com.running.model.SesionGenerada;
import com.running.model.TipoSalida;
import com.running.model.Zona;
import com.running.model.Zonas;
import com.running.registro.SalidaRegistro;
import com.running.service.calculo.GeneradorPlan;
import com.running.service.calculo.Tablas;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProgresoCicloTest {

    private static final LocalDate HOY = LocalDate.of(2026, 11, 2);
    private static final List<Zona> ZONAS = Zonas.desdeFcu(170);
    private final PlanGenerado plan = GeneradorPlan.generar(1,
            new Parametros(Distancia.K10, HOY.plusWeeks(11).plusDays(6), 2, 5, 170, HOY), Tablas.originales(), null);

    private SesionGenerada sesion(int semana, TipoSalida tipo) {
        return plan.semanas().get(semana).sesiones().stream().filter(s -> s.salida().tipo() == tipo).findFirst()
                .orElseThrow();
    }

    private static SalidaRegistro salida(String id, String idPlan, String inicio, int segundos, int metros, Integer como) {
        return new SalidaRegistro(id, idPlan, inicio, segundos, metros, 150, null, null, como, null, "manual", null);
    }

    @Test
    void totalesYSemanas() {
        SesionGenerada s = sesion(0, TipoSalida.FUNDACION);
        List<SalidaRegistro> hechas = List.of(
                salida("a", s.id(), s.dia().fecha() + "T08:00:00", 1800, 5000, 4));
        ProgresoCiclo.Datos d = ProgresoCiclo.calcular(1, plan, hechas, ZONAS);

        assertEquals(plan.semanas().size(), d.semanas().size());
        assertEquals(30, d.semanas().get(0).hecho(), 1e-9);
        assertEquals(1, d.totales().salidas());
        assertEquals(30, d.totales().minutosHechos(), 1e-9);
        assertEquals(5, d.totales().km(), 1e-9);
        double planilla = plan.semanas().stream().mapToDouble(x -> x.planilla()).sum();
        assertEquals(planilla, d.totales().minutosPlanilla(), 1e-9);
        assertEquals(30 / planilla, d.totales().cumplimiento(), 1e-9);
        assertTrue(d.totales().balanceEstimado() >= 0 && d.totales().balanceEstimado() <= 1);
    }

    @Test
    void sinSalidas_todoEnCero() {
        ProgresoCiclo.Datos d = ProgresoCiclo.calcular(1, plan, List.of(), ZONAS);
        assertEquals(0, d.totales().salidas());
        assertEquals(0, d.totales().minutosHechos(), 1e-9);
        assertEquals(0, d.totales().cumplimiento(), 1e-9);
        assertNull(d.totales().balanceEstimado());
        assertTrue(d.evolucionMarcas().isEmpty());
        assertTrue(d.hechoPorDia().isEmpty());
    }

    @Test
    void hechoPorDia_unaVinculadaVaAlDiaDeSuSesion() {
        SesionGenerada s = sesion(1, TipoSalida.FUNDACION);
        // se hizo un día después de lo planeado
        String inicio = s.dia().fecha().plusDays(1) + "T07:00:00";
        ProgresoCiclo.Datos d = ProgresoCiclo.calcular(1, plan, List.of(
                salida("a", s.id(), inicio, 1200, 3000, 3),
                salida("b", s.id(), inicio, 600, 1500, 5)), ZONAS);

        ProgresoCiclo.Hecho h = d.hechoPorDia().get(s.dia().fecha());
        assertEquals(30, h.minutos(), 1e-9);
        assertEquals(5, h.comoTermine());
        assertEquals(1, d.hechoPorDia().size());
    }

    @Test
    void hechoPorDia_unaExtraVaASuPropioDia() {
        LocalDate dia = plan.semanas().get(1).semana().lunes().plusDays(2);
        ProgresoCiclo.Datos d = ProgresoCiclo.calcular(1, plan, List.of(
                salida("x", null, dia + "T18:00:00", 900, 2000, null)), ZONAS);
        assertEquals(15, d.hechoPorDia().get(dia).minutos(), 1e-9);
        assertNull(d.hechoPorDia().get(dia).comoTermine());
    }

    @Test
    void evolucionMarcas_soloLasMejoras_enOrdenDeFecha() {
        ProgresoCiclo.Datos d = ProgresoCiclo.calcular(1, plan, List.of(
                salida("c", null, "2026-11-17T08:00:00", 1470, 5000, null),
                salida("a", null, "2026-11-03T08:00:00", 1500, 5000, null),
                salida("b", null, "2026-11-10T08:00:00", 1440, 5000, null)), ZONAS);

        List<Marca> cincoK = d.evolucionMarcas().get(5.0);
        assertEquals(2, cincoK.size());
        assertEquals(300, cincoK.get(0).ritmoSegKm());
        assertEquals("2026-11-03", cincoK.get(0).fecha());
        assertEquals(288, cincoK.get(1).ritmoSegKm());
        assertEquals("2026-11-10", cincoK.get(1).fecha());
    }

    @Test
    void evolucionMarcas_ignoraLasSalidasSuavesDelPlan() {
        SesionGenerada suave = sesion(0, TipoSalida.FUNDACION);
        ProgresoCiclo.Datos d = ProgresoCiclo.calcular(1, plan, List.of(
                salida("a", suave.id(), suave.dia().fecha() + "T08:00:00", 1500, 5000, null)), ZONAS);
        assertTrue(d.evolucionMarcas().isEmpty());
    }

    @Test
    void fechaInvalida_lanzaUnErrorLegible() {
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> ProgresoCiclo.calcular(1, plan,
                List.of(salida("rota", null, "ayer por la tarde", 900, 2000, null)), ZONAS));
        assertTrue(e.getMessage().contains("rota"));
        assertThrows(IllegalStateException.class, () -> ProgresoCiclo.calcular(1, plan,
                List.of(salida("corta", null, "2026", 900, 2000, null)), ZONAS));
    }

    @Test
    void idPlanHuerfano_secuentaComoExtra_tambienEnMarcas() {
        // el plan se regeneró con otras fechas: el id de la sesión ya no existe
        LocalDate dia = plan.semanas().get(1).semana().lunes().plusDays(1);
        SalidaRegistro huerfana = salida("h", "c1-s9-2020-01-01", dia + "T08:00:00", 1440, 5000, 3);
        ProgresoCiclo.Datos d = ProgresoCiclo.calcular(1, plan, List.of(huerfana), ZONAS);

        assertEquals(24, d.semanas().get(1).hecho(), 1e-9);
        assertEquals(24, d.hechoPorDia().get(dia).minutos(), 1e-9);
        assertEquals(288, d.evolucionMarcas().get(5.0).get(0).ritmoSegKm());
    }
}
