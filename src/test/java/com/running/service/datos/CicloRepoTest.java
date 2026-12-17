package com.running.service.datos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.model.Bloque;
import com.running.model.PlanGenerado;
import com.running.model.Salida;
import com.running.model.SemanaPlan;
import com.running.model.SesionGenerada;
import com.running.model.TipoSemana;
import com.running.model.TipoSalida;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CicloRepoTest {

    @Test
    void ciclo_idaYVuelta(@TempDir Path dir) throws Exception {
        PlanGenerado plan = DatosPrueba.plan(7, 1);
        try (Database db = DatosPrueba.abrir(dir)) {
            CicloRepo repo = new CicloRepo(db, 1);
            assertEquals(7, repo.guardar(plan));
        }
        try (Database db = DatosPrueba.abrir(dir)) {
            CicloRepo repo = new CicloRepo(db, 1);
            assertEquals(plan, repo.cargar(7).orElseThrow());
            List<CicloRepo.Resumen> lista = repo.listar();
            assertEquals(1, lista.size());
            assertEquals(7, lista.get(0).id());
            assertEquals(plan.parametros().inicio(), lista.get(0).inicio());
            assertEquals(plan.semanas().size(), lista.get(0).semanas());
            assertTrue(repo.cargar(99).isEmpty());
        }
    }

    @Test
    void guardaYLeeElTipoDeSemana(@TempDir Path dir) throws Exception {
        PlanGenerado base = DatosPrueba.plan(7, 1);
        TipoSemana[] tipos = {TipoSemana.SUBIDA, TipoSemana.SUBIDA, TipoSemana.DESCARGA};
        List<SemanaPlan> semanas = new java.util.ArrayList<>();
        for (int i = 0; i < tipos.length; i++) {
            SemanaPlan s = base.semanas().get(i);
            semanas.add(new SemanaPlan(s.semana(), s.teoriaKm(), s.planillaKm(), s.balanceBaja(), s.sesiones(), tipos[i]));
        }
        PlanGenerado plan = new PlanGenerado(base.parametros(), semanas, base.avisos());
        try (Database db = DatosPrueba.abrir(dir)) {
            new CicloRepo(db, 1).guardar(plan);
        }
        try (Database db = DatosPrueba.abrir(dir)) {
            assertEquals(plan, new CicloRepo(db, 1).cargar(7).orElseThrow());
            // una base de antes de la columna lee SUBIDA
            db.conexion().createStatement().execute("ALTER TABLE semana DROP COLUMN tipo");
        }
        try (Database db = DatosPrueba.abrir(dir)) {
            assertEquals(TipoSemana.SUBIDA, new CicloRepo(db, 1).cargar(7).orElseThrow().semanas().get(2).tipo());
        }
    }

    @Test
    void siguienteId(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            CicloRepo repo = new CicloRepo(db, 1);
            assertEquals(1, repo.siguienteId());
            repo.guardar(DatosPrueba.plan(7, 1));
            assertEquals(8, repo.siguienteId());
        }
    }

    @Test
    void siguienteId_noReutilizaBorrados(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            CicloRepo repo = new CicloRepo(db, 1);
            repo.guardar(DatosPrueba.plan(7, 1));
            repo.borrar(7);
            assertEquals(8, repo.siguienteId());
            repo.guardar(DatosPrueba.plan(8, 1));
            repo.borrar(8);
            assertEquals(9, repo.siguienteId());
        }
    }

    @Test
    void avisosNulos_noRompen(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            CicloRepo repo = new CicloRepo(db, 1);
            repo.guardar(DatosPrueba.plan(7, 1));
            try (var st = db.conexion().createStatement()) {
                st.executeUpdate("UPDATE ciclo SET avisos_json = 'null'");
            }
            assertTrue(repo.cargar(7).orElseThrow().avisos().isEmpty());
        }
    }

    @Test
    void guardarOtraVezReemplazaElCiclo(@TempDir Path dir) throws Exception {
        PlanGenerado primero = DatosPrueba.plan(7, 1);
        PlanGenerado segundo = DatosPrueba.plan(7, 2);
        assertNotEquals(primero, segundo);
        try (Database db = DatosPrueba.abrir(dir)) {
            CicloRepo repo = new CicloRepo(db, 1);
            repo.guardar(primero);
            repo.guardar(segundo);
            assertEquals(segundo, repo.cargar(7).orElseThrow());
            assertEquals(1, repo.listar().size());
        }
    }

    @Test
    void guardarEdicion(@TempDir Path dir) throws Exception {
        PlanGenerado plan = DatosPrueba.plan(7, 1);
        SesionGenerada original = plan.semanas().get(0).sesiones().get(0);
        Salida nueva = com.running.service.calculo.MenuSalidas.armar(TipoSalida.FUNDACION, 1,
                com.running.service.calculo.Tablas.originales(), com.running.service.ritmos.RitmosPrueba.ejemplo(),
                com.running.model.PerfilVelocidad.SPEEDSTER);
        SesionGenerada editada = new SesionGenerada(original.id(), original.dia(), nueva);
        try (Database db = DatosPrueba.abrir(dir)) {
            CicloRepo repo = new CicloRepo(db, 1);
            repo.guardar(plan);
            repo.guardarEdicion(7, editada);
            PlanGenerado leido = repo.cargar(7).orElseThrow();
            assertEquals(editada, leido.semanas().get(0).sesiones().get(0));
            // La planilla y el balance de la semana se recalculan con la salida nueva
            double km = leido.semanas().get(0).sesiones().stream().mapToDouble(s -> s.salida().km()).sum();
            double minutos = leido.semanas().get(0).sesiones().stream().mapToDouble(s -> s.salida().minutos()).sum();
            double baja = leido.semanas().get(0).sesiones().stream().mapToDouble(s -> s.salida().minutosBaja()).sum();
            assertEquals(km, leido.semanas().get(0).planillaKm(), 1e-9);
            assertEquals(baja / minutos, leido.semanas().get(0).balanceBaja(), 1e-9);
            // Las otras semanas no cambian
            assertEquals(plan.semanas().get(1), leido.semanas().get(1));

            SesionGenerada ajena = new SesionGenerada("c7-s1-1999-01-01", original.dia(), nueva);
            assertThrows(IllegalArgumentException.class, () -> repo.guardarEdicion(7, ajena));
            assertThrows(IllegalArgumentException.class, () -> repo.guardarEdicion(8, editada));
        }
    }

    @Test
    void guardarAjuste(@TempDir Path dir) throws Exception {
        PlanGenerado plan = DatosPrueba.plan(7, 1);
        SesionGenerada original = plan.semanas().get(1).sesiones().get(1);
        Salida nueva = com.running.service.calculo.MenuSalidas.armar(TipoSalida.FUNDACION, 1,
                com.running.service.calculo.Tablas.originales(), com.running.service.ritmos.RitmosPrueba.ejemplo(),
                com.running.model.PerfilVelocidad.SPEEDSTER);
        SesionGenerada editada = new SesionGenerada(original.id(), original.dia(), nueva);
        try (Database db = DatosPrueba.abrir(dir)) {
            CicloRepo repo = new CicloRepo(db, 1);
            repo.guardar(plan);
            assertFalse(repo.ajusteDecidido(7, 2));
            // Dejar igual: queda decidida sin tocar las salidas
            repo.guardarAjuste(7, 3, false, List.of());
            assertTrue(repo.ajusteDecidido(7, 3));
            assertEquals(plan, repo.cargar(7).orElseThrow());

            repo.guardarAjuste(7, 2, true, List.of(editada));
            assertTrue(repo.ajusteDecidido(7, 2));
            PlanGenerado leido = repo.cargar(7).orElseThrow();
            assertEquals(editada, leido.semanas().get(1).sesiones().get(1));
            double km = leido.semanas().get(1).sesiones().stream().mapToDouble(s -> s.salida().km()).sum();
            assertEquals(km, leido.semanas().get(1).planillaKm(), 1e-9);

            // Si un cambio falla, no queda nada guardado (ni la decisión)
            SesionGenerada ajena = new SesionGenerada("c7-s9-d9", original.dia(), nueva);
            assertThrows(IllegalArgumentException.class, () -> repo.guardarAjuste(7, 4, true, List.of(ajena)));
            assertFalse(repo.ajusteDecidido(7, 4));

            // Volver a generar o borrar el ciclo olvida las decisiones
            repo.guardar(plan);
            assertFalse(repo.ajusteDecidido(7, 2));
            repo.guardarAjuste(7, 2, false, List.of());
            repo.borrar(7);
            assertFalse(repo.ajusteDecidido(7, 2));
        }
    }

    @Test
    void borrar(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            CicloRepo repo = new CicloRepo(db, 1);
            repo.guardar(DatosPrueba.plan(7, 1));
            repo.guardar(DatosPrueba.plan(8, 1));
            repo.borrar(7);
            assertTrue(repo.cargar(7).isEmpty());
            assertFalse(repo.cargar(8).isEmpty());
            assertEquals(1, repo.listar().size());
            for (String t : new String[]{"semana", "salida_plan", "bloque"}) {
                try (var st = db.conexion().createStatement();
                     var rs = st.executeQuery("SELECT COUNT(*) FROM " + t + " WHERE "
                             + (t.equals("bloque") ? "salida_id LIKE 'c7-%'" : "ciclo_id = 7"))) {
                    rs.next();
                    assertEquals(0, rs.getInt(1), t);
                }
            }
        }
    }

    @Test
    void guardarEdicion_coincideConElRecalculoDeEditorPlan(@TempDir Path dir) throws Exception {
        PlanGenerado plan = DatosPrueba.plan(7, 1);
        SesionGenerada original = plan.semanas().get(1).sesiones().get(0);
        SesionGenerada nueva = com.running.service.calculo.EditorPlan.editar(original, TipoSalida.RECUPERACION, 1,
                com.running.service.calculo.Tablas.originales(), com.running.service.ritmos.RitmosPrueba.ejemplo(),
                com.running.model.PerfilVelocidad.SPEEDSTER);
        try (Database db = DatosPrueba.abrir(dir)) {
            CicloRepo repo = new CicloRepo(db, 1);
            repo.guardar(plan);
            repo.guardarEdicion(7, nueva);

            PlanGenerado enBase = repo.cargar(7).orElseThrow();
            PlanGenerado enMemoria = com.running.service.calculo.EditorPlan.reemplazar(plan, nueva);
            assertEquals(enMemoria.semanas().get(1).planillaKm(), enBase.semanas().get(1).planillaKm(), 1e-9);
            assertEquals(enMemoria.semanas().get(1).balanceBaja(), enBase.semanas().get(1).balanceBaja(), 1e-9);
            assertEquals(enMemoria.semanas().get(1).teoriaKm(), enBase.semanas().get(1).teoriaKm(), 1e-9);
            assertEquals(enMemoria.semanas().get(1).sesiones(), enBase.semanas().get(1).sesiones());
        }
    }

    @Test
    void regenerarConOtrasFechas_conservaTodasLasSalidasHechas(@TempDir Path dir) throws Exception {
        PlanGenerado viejo = DatosPrueba.plan(7, 1);
        try (Database db = DatosPrueba.abrir(dir)) {
            CicloRepo repo = new CicloRepo(db, 1);
            RegistroRepo registro = new RegistroRepo(db, 1);
            repo.guardar(viejo);
            String idViejo = viejo.semanas().get(0).sesiones().get(0).id();
            registro.importar(DatosPrueba.registro(
                    DatosPrueba.salida("v", idViejo, DatosPrueba.HOY.toString(), 1800),
                    DatosPrueba.salida("x", null, DatosPrueba.HOY.plusDays(2).toString(), 900)));
            var antes = registro.listar(7);
            assertEquals(2, antes.size());

            // mismo ciclo, otras fechas
            PlanGenerado nuevo = com.running.service.calculo.GeneradorPlan.generar(7,
                    new com.running.model.Parametros(viejo.parametros().distancia(),
                            1, 4, DatosPrueba.HOY.plusWeeks(1),
                            viejo.parametros().bloques()),
                    com.running.service.calculo.Tablas.originales(), com.running.service.ritmos.RitmosPrueba.ejemplo(),
                    com.running.model.PerfilVelocidad.SPEEDSTER);
            repo.guardar(nuevo);

            assertEquals(2, filasHechas(db));
            assertEquals(antes, registro.listar(7));
            // Los ids son por semana y día: regenerar los conserva y lo hecho sigue vinculado
            assertTrue(nuevo.semanas().stream().flatMap(s -> s.sesiones().stream())
                    .anyMatch(s -> s.id().equals(idViejo)));
        }
    }

    private static int filasHechas(Database db) throws Exception {
        try (var st = db.conexion().createStatement(); var rs = st.executeQuery("SELECT COUNT(*) FROM salida_hecha")) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
