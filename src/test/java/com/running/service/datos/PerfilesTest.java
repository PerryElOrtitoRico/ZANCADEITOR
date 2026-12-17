package com.running.service.datos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.running.model.Corredor;
import com.running.model.PerfilVelocidad;
import com.running.model.PlanGenerado;
import com.running.model.Zapatilla;
import com.running.registro.RegistroArchivo;
import com.running.registro.SalidaRegistro;
import com.running.registro.UsoZapatilla;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Dos perfiles en la misma base: lo de uno nunca aparece ni suma en el otro. */
class PerfilesTest {

    private static String idPrimeraSesion(PlanGenerado plan) {
        return plan.semanas().get(0).sesiones().get(0).id();
    }

    private static String lunes(PlanGenerado plan) {
        return plan.semanas().get(0).semana().lunes().toString();
    }

    @Test
    void ciclosDeCadaPerfil(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            long ana = new UsuarioRepo(db).crear("Ana").id();
            new CicloRepo(db, 1).guardar(DatosPrueba.plan(7, 1));
            new CicloRepo(db, ana).guardar(DatosPrueba.plan(8, 1));
            assertEquals(List.of(7L), new CicloRepo(db, 1).listar().stream().map(CicloRepo.Resumen::id).toList());
            assertEquals(List.of(8L), new CicloRepo(db, ana).listar().stream().map(CicloRepo.Resumen::id).toList());
            assertTrue(new CicloRepo(db, ana).cargar(7).isEmpty());
            assertTrue(new CicloRepo(db, 1).cargar(7).isPresent());
            // El id sigue siendo único en toda la base
            assertEquals(9, new CicloRepo(db, ana).siguienteId());
        }
    }

    @Test
    void marcasEnLosMismosKmNoSePisan(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            long ana = new UsuarioRepo(db).crear("Ana").id();
            new CorredorRepo(db, 1).guardar(new Corredor(180, null, PerfilVelocidad.SPEEDSTER, Map.of(10.0, 3000)));
            new CorredorRepo(db, ana).guardar(new Corredor(170, null, PerfilVelocidad.ENDURANCE_MONSTER, Map.of(10.0, 3300)));
            assertEquals(Map.of(10.0, 3000), new CorredorRepo(db, 1).cargar().marcasManual());
            assertEquals(180, new CorredorRepo(db, 1).cargar().fcu());
            assertEquals(Map.of(10.0, 3300), new CorredorRepo(db, ana).cargar().marcasManual());
            assertEquals(PerfilVelocidad.ENDURANCE_MONSTER, new CorredorRepo(db, ana).cargar().perfil());
        }
    }

    @Test
    void corredorNuevoArrancaConValoresPorDefecto(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            new CorredorRepo(db, 1).guardar(new Corredor(180, null, PerfilVelocidad.ENDURANCE_MONSTER, Map.of(5.0, 1400)));
            long ana = new UsuarioRepo(db).crear("Ana").id();
            CorredorRepo repo = new CorredorRepo(db, ana);
            assertEquals(new Corredor(0, null, PerfilVelocidad.SPEEDSTER, Map.of()), repo.cargar());
            // Guardar un perfil sin fila la crea
            repo.guardar(new Corredor(165, null, PerfilVelocidad.SPEEDSTER, Map.of()));
            assertEquals(165, repo.cargar().fcu());
        }
    }

    @Test
    void zapatillaSumaSoloSalidasDeSuPerfil(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            long ana = new UsuarioRepo(db).crear("Ana").id();
            Zapatilla z = new ZapatillaRepo(db, 1).guardar(new Zapatilla(null, "Nike", "Pegasus",
                    List.of(UsoZapatilla.BASE), 700, 0));
            SalidaRegistro conZapa = new SalidaRegistro("a", null, "2026-12-01T08:00:00", 3000, 10000, null, null,
                    null, null, null, "celular", null, null, null, z.id());
            SalidaRegistro ajena = new SalidaRegistro("b", null, "2026-12-01T08:00:00", 3000, 8000, null, null,
                    null, null, null, "celular", null, null, null, z.id());
            new RegistroRepo(db, 1).importar(DatosPrueba.registro(conZapa));
            new RegistroRepo(db, ana).importar(DatosPrueba.registro(ajena));
            assertEquals(10.0, new ZapatillaRepo(db, 1).kmHechos().get(z.id()), 1e-9);
            assertEquals(List.of("a"), new ZapatillaRepo(db, 1).idsContados());
            assertEquals(List.of(), new ZapatillaRepo(db, ana).listar());
            assertEquals(Map.of(), new ZapatillaRepo(db, ana).kmHechos());
            assertEquals(List.of(), new ZapatillaRepo(db, ana).idsContados());
        }
    }

    @Test
    void registroDeCicloAjenoSeRechaza(@TempDir Path dir) throws Exception {
        PlanGenerado plan = DatosPrueba.plan(7, 1);
        try (Database db = DatosPrueba.abrir(dir)) {
            long ana = new UsuarioRepo(db).crear("Ana").id();
            new CicloRepo(db, ana).guardar(plan);
            RegistroArchivo registro = new RegistroArchivo(RegistroArchivo.FORMATO, RegistroArchivo.VERSION,
                    List.of(DatosPrueba.salida("a", idPrimeraSesion(plan), lunes(plan), 1800)), List.of(), 7L,
                    "2026-12-01T10:00:00");
            RegistroDeOtroPerfilException e = assertThrows(RegistroDeOtroPerfilException.class,
                    () -> new RegistroRepo(db, 1).importar(registro));
            assertEquals("Ana", e.nombrePerfil());
            assertEquals(List.of(), new RegistroRepo(db, ana).listar(7));
            assertEquals(List.of(), new RegistroRepo(db, 1).listarEntre(DatosPrueba.HOY.minusYears(1),
                    DatosPrueba.HOY.plusYears(1)));
        }
    }

    @Test
    void salidaQueYaEstaEnOtroPerfilNoSePisa(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            long ana = new UsuarioRepo(db).crear("Ana").id();
            String fecha = DatosPrueba.HOY.toString();
            new RegistroRepo(db, ana).importar(DatosPrueba.registro(DatosPrueba.salida("a", null, fecha, 1800)));
            RegistroRepo franco = new RegistroRepo(db, 1);
            RegistroRepo.Resultado r = franco.importar(DatosPrueba.registro(DatosPrueba.salida("a", null, fecha, 999)));
            assertEquals(1, r.deOtroPerfil());
            // Tampoco se borra desde el otro perfil
            franco.importar(DatosPrueba.registro(new SalidaRegistro("a", null, fecha + "T08:00:00", 999, 5000, null,
                    null, null, null, null, "manual", null, true, null, null)));
            List<SalidaRegistro> deAna = new RegistroRepo(db, ana).listarEntre(DatosPrueba.HOY, DatosPrueba.HOY.plusDays(1));
            assertEquals(1, deAna.size());
            assertEquals(1800, deAna.get(0).segundos());
            assertEquals(List.of(), franco.listarEntre(DatosPrueba.HOY, DatosPrueba.HOY.plusDays(1)));
        }
    }

    @Test
    void salidaSinCicloVaAlPerfilAbierto(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            long ana = new UsuarioRepo(db).crear("Ana").id();
            String fecha = DatosPrueba.HOY.toString();
            RegistroRepo.Resultado r = new RegistroRepo(db, ana)
                    .importar(DatosPrueba.registro(DatosPrueba.salida("a", null, fecha, 1800)));
            assertEquals(1, r.sinCiclo());
            assertEquals(1, new RegistroRepo(db, ana).listarEntre(DatosPrueba.HOY, DatosPrueba.HOY.plusDays(1)).size());
            assertEquals(0, new RegistroRepo(db, 1).listarEntre(DatosPrueba.HOY, DatosPrueba.HOY.plusDays(1)).size());
        }
    }

    @Test
    void cicloDeLaFechaIgnoraCiclosAjenos(@TempDir Path dir) throws Exception {
        PlanGenerado plan = DatosPrueba.plan(7, 1);
        try (Database db = DatosPrueba.abrir(dir)) {
            long ana = new UsuarioRepo(db).crear("Ana").id();
            new CicloRepo(db, 1).guardar(plan);
            RegistroRepo.Resultado r = new RegistroRepo(db, ana)
                    .importar(DatosPrueba.registro(DatosPrueba.salida("a", null, lunes(plan), 1800)));
            assertEquals(1, r.sinCiclo());
            assertEquals(List.of(), new RegistroRepo(db, 1).listar(7));
            // Una sesión de un ciclo ajeno tampoco entra
            RegistroRepo.Resultado ajena = new RegistroRepo(db, ana)
                    .importar(DatosPrueba.registro(DatosPrueba.salida("b", idPrimeraSesion(plan), lunes(plan), 1800)));
            assertEquals(1, ajena.deOtroPerfil());
            assertEquals(List.of(), new RegistroRepo(db, 1).listar(7));
        }
    }

    private static RegistroArchivo registroDelCiclo(long cicloId, SalidaRegistro salida) {
        return new RegistroArchivo(RegistroArchivo.FORMATO, RegistroArchivo.VERSION, List.of(salida), List.of(), cicloId,
                "2026-12-01T10:00:00");
    }

    @Test
    void registroYaImportadoEnOtroPerfilNoSeDaPorImportado(@TempDir Path dir) throws Exception {
        PlanGenerado plan = DatosPrueba.plan(7, 1);
        try (Database db = DatosPrueba.abrir(dir)) {
            long ana = new UsuarioRepo(db).crear("Ana").id();
            new CicloRepo(db, ana).guardar(plan);
            RegistroArchivo registro = registroDelCiclo(7, DatosPrueba.salida("a", idPrimeraSesion(plan), lunes(plan), 1800));
            new RegistroRepo(db, ana).importar(registro);
            RegistroRepo franco = new RegistroRepo(db, 1);
            assertTrue(new RegistroRepo(db, ana).yaImportado(registro));
            assertEquals(false, franco.yaImportado(registro));
            assertEquals(false, franco.esMasViejoQueElImportado(registro));
            assertThrows(RegistroDeOtroPerfilException.class, () -> franco.importar(registro));
        }
    }

    @Test
    void traerDelCelularSigueDespuesDeUnRegistroAjeno(@TempDir Path dir) throws Exception {
        PlanGenerado deAna = DatosPrueba.plan(7, 1);
        PlanGenerado deFranco = DatosPrueba.plan(8, 1);
        try (Database db = DatosPrueba.abrir(dir)) {
            long ana = new UsuarioRepo(db).crear("Ana").id();
            new CicloRepo(db, ana).guardar(deAna);
            new CicloRepo(db, 1).guardar(deFranco);
            var textos = new java.util.LinkedHashMap<String, String>();
            textos.put("ajeno", com.running.registro.JsonRunning.aJson(
                    registroDelCiclo(7, DatosPrueba.salida("a", idPrimeraSesion(deAna), lunes(deAna), 1800))));
            textos.put("propio", com.running.registro.JsonRunning.aJson(
                    registroDelCiclo(8, DatosPrueba.salida("b", idPrimeraSesion(deFranco), lunes(deFranco), 1800))));
            var res = IntercambioArchivos.importarDeTextos(textos, new RegistroRepo(db, 1));
            assertEquals("Este registro es del perfil Ana: abrilo desde ese perfil", res.get(0).omitido());
            assertEquals(1, res.get(1).importacion().total());
            assertEquals(List.of("b"), new RegistroRepo(db, 1).listar(8).stream().map(SalidaRegistro::id).toList());
        }
    }

    @Test
    void mensajeCuentaLasDeOtroPerfil() {
        assertEquals("Se importó 1 salida. 2 salidas son de otro perfil y no se importaron.",
                new IntercambioArchivos.Importacion(3, 0, 0, 0, new java.util.TreeMap<>(), null, 2).mensaje());
    }

    @Test
    void zapatillaDeOtroPerfilNoSeToma(@TempDir Path dir) throws Exception {
        try (Database db = DatosPrueba.abrir(dir)) {
            long ana = new UsuarioRepo(db).crear("Ana").id();
            Zapatilla z = new ZapatillaRepo(db, 1).guardar(new Zapatilla(null, "Nike", "Pegasus",
                    List.of(UsoZapatilla.BASE), 700, 0));
            assertThrows(IllegalArgumentException.class, () -> new ZapatillaRepo(db, ana).guardar(z));
            assertEquals(List.of(z), new ZapatillaRepo(db, 1).listar());
        }
    }
}
