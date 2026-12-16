package com.running.service.analisis;

import static com.running.model.PerfilVelocidad.SPEEDSTER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.model.BloquePrograma;
import com.running.model.Distancia;
import com.running.model.Fase;
import com.running.model.Parametros;
import com.running.model.PlanGenerado;
import com.running.registro.SalidaRegistro;
import com.running.service.calculo.GeneradorPlan;
import com.running.service.calculo.Tablas;
import com.running.service.ritmos.RitmosPrueba;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProgresoCicloTest {

    private final PlanGenerado plan = GeneradorPlan.generar(3, new Parametros(Distancia.K5, 3, 3,
            LocalDate.of(2026, 11, 30), List.of(new BloquePrograma(Fase.BASE, 2))), Tablas.originales(),
            RitmosPrueba.ejemplo(), SPEEDSTER);

    private static SalidaRegistro hecha(String id, String idPlan, String fecha, int metros, Integer como) {
        return new SalidaRegistro(id, idPlan, fecha + "T08:00:00", 1800, metros, null, null, null, como, null, "tcx", null);
    }

    @Test
    void dosDeTresDiasHechos() {
        ProgresoCiclo.Datos d = ProgresoCiclo.calcular(3, plan, List.of(hecha("a", "c3-s1-d1", "2026-11-30", 6000, 3),
                hecha("b", "c3-s1-d2", "2026-12-02", 5000, null)), LocalDate.of(2026, 12, 3));
        double planilla = plan.semanas().get(0).planillaKm();
        assertEquals(planilla, d.semanas().get(0).planillaKm(), 1e-9);
        assertEquals(11.0, d.semanas().get(0).hechoKm(), 1e-9);
        assertEquals(11.0 / planilla, d.semanas().get(0).cumplimiento(), 1e-9);
        assertEquals(new ProgresoCiclo.Hecho(6.0, 30, 3), d.hechoPorSesion().get("c3-s1-d1"));
        assertEquals(11.0 / planilla, d.totales().cumplimientoHastaHoy(), 1e-9);
    }

    @Test
    void borradaNoCuenta() {
        SalidaRegistro borrada = new SalidaRegistro("a", "c3-s1-d1", "2026-11-30T08:00:00", 1800, 6000, null, null, null,
                null, null, "tcx", null, true);
        assertEquals(0, ProgresoCiclo.calcular(3, plan, List.of(borrada), LocalDate.of(2026, 12, 3)).totales().kmHechos(), 1e-9);
    }

    @Test
    void fechaRotaDaMensajeClaro() {
        SalidaRegistro rota = new SalidaRegistro("a", null, "ayer", 1800, 6000, null, null, null, null, null, "tcx", null);
        assertThrows(IllegalStateException.class, () -> ProgresoCiclo.calcular(3, plan, List.of(rota), LocalDate.of(2026, 12, 3)));
    }

    @Test
    void elDetalleDeUnaSalidaDelPlanTraeLasVueltasContraElPlan() {
        var vueltas = List.of(new com.running.registro.VueltaTcx(null, 372, 1000, "Active", null, null, null, null,
                null), new com.running.registro.VueltaTcx(null, 360, 1000, "Active", null, null, null, null, null));
        var detalle = new com.running.registro.DetalleTcx(null, null, null, null, null, null, null, null, null,
                vueltas);
        var s = new SalidaRegistro("a", "c3-s1-d1", "2026-11-30T08:00:00", 732, 2000, null, null, null, null, null,
                "tcx", "x", null, detalle);
        var extra = new SalidaRegistro("b", null, "2026-12-01T08:00:00", 732, 2000, null, null, null, null, null,
                "tcx", "y", null, detalle);

        String texto = ProgresoCiclo.calcular(3, plan, List.of(s, extra), LocalDate.of(2026, 12, 3))
                .hechoPorSesion().get("c3-s1-d1").detalle();

        assertTrue(texto.contains("Contra el plan:\n  1. 1,00 km · 6:12/km"), texto);
        assertTrue(texto.contains("2. 1,00 km · 6:00/km"), texto);
    }

    @Test
    void elDetalleMuestraLaZapatillaConocida() {
        var con = new SalidaRegistro("a", "c3-s1-d1", "2026-11-30T08:00:00", 1800, 6000, null, null, null, null, null,
                "celular", null, null, null, "z1");
        var desconocida = new SalidaRegistro("b", "c3-s1-d2", "2026-12-02T08:00:00", 1800, 5000, null, null, null, null,
                null, "celular", null, null, null, "borrada");
        var d = ProgresoCiclo.calcular(3, plan, List.of(con, desconocida), LocalDate.of(2026, 12, 3),
                java.util.Map.of("z1", "Nike Pegasus"));
        assertEquals("2026-11-30\nZapatilla: Nike Pegasus", d.hechoPorSesion().get("c3-s1-d1").detalle());
        assertEquals(null, d.hechoPorSesion().get("c3-s1-d2").detalle());
    }
}
