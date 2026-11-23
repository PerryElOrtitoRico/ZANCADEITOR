package com.running.registro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class VinculadorTest {

    private static SesionPlan dia(int semana, int dia) {
        return new SesionPlan("c1-s" + semana + "-d" + dia, semana, dia, "RODAJE", null, "FUNDACION", 3, 30, 4.3, List.of());
    }

    private static final SesionPlan CARRERA = new SesionPlan("c1-s2-carrera", 2, 0, "CARRERA", "2026-12-09", "CARRERA",
            0, 0, 5, List.of());
    private static final PlanArchivo PLAN = new PlanArchivo(PlanArchivo.FORMATO, PlanArchivo.VERSION, 1, "5K",
            List.of(new SemanaArchivo(1, "2026-11-30", "BASE"), new SemanaArchivo(2, "2026-12-07", "TAPER")), List.of(),
            List.of(dia(1, 1), dia(1, 2), dia(1, 3), dia(2, 1), CARRERA));

    private static ActividadTcx actividad(String fecha) {
        return new ActividadTcx(fecha + "T11:00:00.000Z", fecha + "T08:00:00", 1800, 5000, null, null, null);
    }

    private static SalidaRegistro hecha(String id, String idPlan, Boolean borrada) {
        return new SalidaRegistro(id, idPlan, "2026-11-30T08:00:00", 1800, 5000, null, null, null, null, null, "tcx",
                null, borrada);
    }

    private static RegistroArchivo registro(SalidaRegistro... s) {
        return new RegistroArchivo(RegistroArchivo.FORMATO, RegistroArchivo.VERSION, List.of(s), List.of(), null, null);
    }

    @Test
    void proponePrimerDiaPendiente() {
        RegistroArchivo r = registro(hecha("x", "c1-s1-d1", null));
        assertEquals(Optional.of(dia(1, 2)), Vinculador.proponer(actividad("2026-11-30"), PLAN, r));
        assertEquals(Optional.of(dia(1, 1)), Vinculador.proponer(actividad("2026-12-06"), PLAN, registro()));
    }

    @Test
    void semanaCompletaNoPropone() {
        RegistroArchivo r = registro(hecha("a", "c1-s1-d1", null), hecha("b", "c1-s1-d2", null), hecha("c", "c1-s1-d3", null));
        assertEquals(Optional.empty(), Vinculador.proponer(actividad("2026-12-02"), PLAN, r));
    }

    @Test
    void diaDeCarreraProponeCarrera() {
        assertEquals(Optional.of(CARRERA), Vinculador.proponer(actividad("2026-12-09"), PLAN, registro()));
    }

    @Test
    void laSemanaDeLaCarreraNoProponeLaCarreraOtroDia() {
        assertEquals(Optional.of(dia(2, 1)), Vinculador.proponer(actividad("2026-12-07"), PLAN, registro()));
    }

    @Test
    void fueraDelPlanNoPropone() {
        assertEquals(Optional.empty(), Vinculador.proponer(actividad("2026-12-20"), PLAN, registro()));
        assertEquals(OptionalInt.empty(), Vinculador.semanaDe(PLAN, LocalDate.of(2026, 11, 29)));
        assertEquals(OptionalInt.of(2), Vinculador.semanaDe(PLAN, LocalDate.of(2026, 12, 13)));
    }

    @Test
    void borradaNoOcupa() {
        RegistroArchivo r = registro(hecha("x", "c1-s1-d1", true));
        assertEquals(Optional.of(dia(1, 1)), Vinculador.proponer(actividad("2026-11-30"), PLAN, r));
    }

    @Test
    void laMismaActividadSigueVinculada() {
        ActividadTcx a = actividad("2026-11-30");
        RegistroArchivo r = registro(hecha(RegistroMutable.idDeActividad(a), "c1-s1-d1", null));
        assertTrue(Vinculador.proponer(a, PLAN, r).isPresent());
        assertEquals("c1-s1-d1", Vinculador.proponer(a, PLAN, r).get().id());
    }

    @Test
    void cargaManualProponeElPrimerDiaPendiente() {
        RegistroArchivo r = registro(hecha("x", "c1-s1-d1", null));
        assertEquals(Optional.of(dia(1, 2)), Vinculador.proponer("2026-12-01", null, PLAN, r));
        assertEquals(Optional.of(dia(1, 1)), Vinculador.proponer("2026-12-01", "x", PLAN, r));
    }

    @Test
    void despuesDeLaCarreraNoProponeLasPrevias() {
        assertEquals(Optional.empty(), Vinculador.proponer(actividad("2026-12-11"), PLAN, registro()));
    }
}
