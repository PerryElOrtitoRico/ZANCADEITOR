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
import com.running.service.calculo.EntradaPlan;
import com.running.service.calculo.GeneradorPlan;
import com.running.service.calculo.Tablas;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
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
    void idPlanHuerfano_secuentaComoExtraPeroNoEntraEnMarcas() {
        // el plan se regeneró con otras fechas: el id de la sesión ya no existe
        LocalDate dia = plan.semanas().get(1).semana().lunes().plusDays(1);
        SalidaRegistro huerfana = salida("h", "c1-s9-2020-01-01", dia + "T08:00:00", 1440, 5000, 3);
        ProgresoCiclo.Datos d = ProgresoCiclo.calcular(1, plan, List.of(huerfana), ZONAS);

        assertEquals(24, d.semanas().get(1).hecho(), 1e-9);
        assertEquals(24, d.hechoPorDia().get(dia).minutos(), 1e-9);
        assertTrue(d.evolucionMarcas().isEmpty()); // no se sabe su tipo
    }

    @Test
    void salidaFueraDeLasSemanasDelPlan_seCuentaEnFueraDelPlan() {
        ProgresoCiclo.Datos d = ProgresoCiclo.calcular(1, plan, List.of(
                salida("antes", null, HOY.minusWeeks(3) + "T08:00:00", 1800, 5000, null),
                salida("despues", null, HOY.plusWeeks(20) + "T08:00:00", 600, 2000, null)), ZONAS);

        assertEquals(2, d.totales().salidas());
        assertEquals(0, d.totales().minutosHechos(), 1e-9);
        assertEquals(2, d.totales().fueraDelPlan().salidas());
        assertEquals(40, d.totales().fueraDelPlan().minutos(), 1e-9);
        assertEquals(7, d.totales().fueraDelPlan().km(), 1e-9);
    }

    @Test
    void regenerarAMitadDeCiclo_conservaLasSemanasYLoHecho() {
        // 10K de 12 semanas, 5 días por semana; se hicieron 25 salidas hasta la semana 6
        Parametros original = new Parametros(Distancia.K10, HOY.plusWeeks(11).plusDays(6), 2, 5, 170, HOY);
        PlanGenerado viejo = GeneradorPlan.generar(1, original, Tablas.originales(), null);
        assertEquals(12, viejo.semanas().size());
        List<SalidaRegistro> hechas = new java.util.ArrayList<>();
        for (int sem = 0; sem < 6 && hechas.size() < 25; sem++) {
            for (SesionGenerada s : viejo.semanas().get(sem).sesiones()) {
                if (hechas.size() < 25 && s.salida().tipo() != TipoSalida.CARRERA) {
                    hechas.add(salida("s" + hechas.size(), s.id(), s.dia().fecha() + "T08:00:00", 1800, 5000, null));
                }
            }
        }
        assertEquals(25, hechas.size());
        ProgresoCiclo.Datos antes = ProgresoCiclo.calcular(1, viejo, hechas, ZONAS);

        // Estamos en la semana 6: regenerar con 4 días usa el «hoy» guardado, no el de ahora
        LocalDate ahora = HOY.plusWeeks(5).plusDays(2);
        Parametros nuevos = new Parametros(Distancia.K10, original.carrera(), 2, 4, 170,
                EntradaPlan.hoyDelCiclo(Optional.of(viejo), ahora));
        PlanGenerado regenerado = GeneradorPlan.generar(1, nuevos, Tablas.originales(), null);
        ProgresoCiclo.Datos despues = ProgresoCiclo.calcular(1, regenerado, hechas, ZONAS);

        assertEquals(viejo.semanas().stream().map(x -> x.semana().lunes()).toList(),
                regenerado.semanas().stream().map(x -> x.semana().lunes()).toList());
        assertEquals(antes.totales().minutosHechos(), despues.totales().minutosHechos(), 1e-9);
        assertEquals(0, despues.totales().fueraDelPlan().salidas());
        for (int i = 0; i < 12; i++) {
            assertEquals(antes.semanas().get(i).hecho(), despues.semanas().get(i).hecho(), 1e-9);
        }
    }

    @Test
    void hoyDelCiclo_sinCicloPrevioEsAhora() {
        assertEquals(HOY, EntradaPlan.hoyDelCiclo(Optional.empty(), HOY));
    }

    @Test
    void extrasSinFc_noCambianElBalanceTotal() {
        SesionGenerada s = sesion(0, TipoSalida.FUNDACION);
        SalidaRegistro base = salida("a", s.id(), s.dia().fecha() + "T08:00:00", 1800, 5000, null);
        Double sin = ProgresoCiclo.calcular(1, plan, List.of(base), ZONAS).totales().balanceEstimado();
        assertTrue(sin != null);

        LocalDate otraSemana = plan.semanas().get(2).semana().lunes();
        List<SalidaRegistro> conExtras = List.of(base,
                sinFc("x1", otraSemana.plusDays(1)), sinFc("x2", otraSemana.plusDays(2)),
                sinFc("x3", otraSemana.plusDays(3)));
        ProgresoCiclo.Datos d = ProgresoCiclo.calcular(1, plan, conExtras, ZONAS);

        assertEquals(sin, d.totales().balanceEstimado(), 1e-9);
        assertEquals(0, d.semanas().get(2).evaluable(), 1e-9);
        assertEquals(30, d.semanas().get(0).evaluable(), 1e-9);
        assertEquals(30 + 3 * 20, d.totales().minutosHechos(), 1e-9);
    }

    @Test
    void soloExtrasSinFc_noHayBalance() {
        LocalDate lunes = plan.semanas().get(1).semana().lunes();
        ProgresoCiclo.Datos d = ProgresoCiclo.calcular(1, plan, List.of(sinFc("x", lunes.plusDays(1))), ZONAS);
        assertNull(d.totales().balanceEstimado());
    }

    private static SalidaRegistro sinFc(String id, LocalDate dia) {
        return new SalidaRegistro(id, null, dia + "T08:00:00", 1200, 3000, null, null, null, null, null, "manual", null);
    }

    @Test
    void lasBorradasNoCuentanEnNada() {
        SesionGenerada s = sesion(0, TipoSalida.FUNDACION);
        SalidaRegistro viva = salida("a", s.id(), s.dia().fecha() + "T08:00:00", 1800, 5000, 4);
        LocalDate dia = plan.semanas().get(2).semana().lunes().plusDays(1);
        SalidaRegistro borrada = new SalidaRegistro("b", null, dia + "T08:00:00", 1500, 5000, 150, null, null, 3, null,
                "manual", null, true);

        ProgresoCiclo.Datos d = ProgresoCiclo.calcular(1, plan, List.of(viva, borrada), ZONAS);

        assertEquals(1, d.totales().salidas());
        assertEquals(30, d.totales().minutosHechos(), 1e-9);
        assertEquals(0, d.semanas().get(2).hecho(), 1e-9);
        assertEquals(1, d.hechoPorDia().size());
        assertTrue(d.evolucionMarcas().isEmpty());
    }

    @Test
    void unaSemanaSinSesiones_tieneSuFila() {
        List<com.running.model.SemanaPlan> semanas = new java.util.ArrayList<>(plan.semanas());
        com.running.model.SemanaPlan primera = semanas.get(0);
        com.running.model.SemanaPlan ultima = semanas.get(semanas.size() - 1);
        semanas.set(0, new com.running.model.SemanaPlan(primera.semana(), 0, 0, 0, List.of()));
        semanas.set(5, new com.running.model.SemanaPlan(semanas.get(5).semana(), 0, 0, 0, List.of()));
        semanas.set(semanas.size() - 1, new com.running.model.SemanaPlan(ultima.semana(), 0, 0, 0, List.of()));
        PlanGenerado rala = new PlanGenerado(plan.parametros(), semanas, plan.avisos());
        LocalDate dia = primera.semana().lunes().plusDays(1);

        ProgresoCiclo.Datos d = ProgresoCiclo.calcular(1, rala, List.of(
                salida("x", null, dia + "T08:00:00", 1200, 3000, null)), ZONAS);

        assertEquals(plan.semanas().size(), d.semanas().size());
        for (int i = 0; i < d.semanas().size(); i++) {
            assertEquals(plan.semanas().get(i).semana().numero(), d.semanas().get(i).semana());
        }
        assertEquals(20, d.semanas().get(0).hecho(), 1e-9);
        assertEquals(0, d.semanas().get(5).planilla(), 1e-9);
        assertEquals(0, d.totales().fueraDelPlan().salidas());
    }

    @Test
    void cumplimientoHastaHoy_soloCuentaLoPlaneadoHastaEseDia() {
        SesionGenerada s0 = sesion(0, TipoSalida.FUNDACION);
        List<SalidaRegistro> hechas = List.of(salida("a", s0.id(), s0.dia().fecha() + "T08:00:00", 1800, 5000, null));
        LocalDate hoy = plan.semanas().get(1).semana().lunes().plusDays(6);

        ProgresoCiclo.Totales t = ProgresoCiclo.calcular(1, plan, hechas, ZONAS, hoy).totales();

        double planeadoHastaHoy = 0;
        for (int i = 0; i <= 1; i++) {
            for (SesionGenerada s : plan.semanas().get(i).sesiones()) {
                if (!s.dia().carrera()) planeadoHastaHoy += s.salida().minutos();
            }
        }
        assertEquals(planeadoHastaHoy, t.minutosPlanillaHastaHoy(), 1e-9);
        assertEquals(30 / planeadoHastaHoy, t.cumplimientoHastaHoy(), 1e-9);
        assertTrue(t.cumplimientoHastaHoy() > t.cumplimiento(), "el del ciclo completo es más bajo");
        // antes de que empiece el ciclo todavía no había nada planeado
        ProgresoCiclo.Totales antes = ProgresoCiclo.calcular(1, plan, hechas, ZONAS, HOY.minusDays(1)).totales();
        assertEquals(0, antes.minutosPlanillaHastaHoy(), 1e-9);
        assertEquals(0, antes.cumplimientoHastaHoy(), 1e-9);
    }
}
