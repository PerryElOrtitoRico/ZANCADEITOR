package com.running.service.datos;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.running.model.PlanGenerado;
import com.running.registro.SalidaRegistro;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RegistroRepoTest {

    private static String idPrimeraSesion(PlanGenerado plan) {
        return plan.semanas().get(0).sesiones().get(0).id();
    }

    @Test
    void registro_reimportarNoDuplica(@TempDir Path dir) throws Exception {
        PlanGenerado plan = DatosPrueba.plan(7, 1);
        String idPlan = idPrimeraSesion(plan);
        String fecha = plan.semanas().get(0).sesiones().get(0).dia().fecha().toString();
        try (Database db = DatosPrueba.abrir(dir)) {
            new CicloRepo(db).guardar(plan);
            RegistroRepo repo = new RegistroRepo(db);
            repo.importar(DatosPrueba.registro(DatosPrueba.salida("a", idPlan, fecha, 1800),
                    DatosPrueba.salida("b", null, fecha, 1200)));
            assertEquals(2, repo.listar(7).size());
            // Reimportar el mismo archivo con un dato corregido reemplaza, no duplica
            repo.importar(DatosPrueba.registro(DatosPrueba.salida("a", idPlan, fecha, 1900)));
            List<SalidaRegistro> salidas = repo.listar(7);
            assertEquals(2, salidas.size());
            assertEquals(1900, salidas.stream().filter(s -> s.id().equals("a")).findFirst().orElseThrow().segundos());
        }
    }

    @Test
    void importarNoPisaOtrosCiclos(@TempDir Path dir) throws Exception {
        PlanGenerado uno = DatosPrueba.plan(7, 1);
        PlanGenerado otro = DatosPrueba.plan(8, 1);
        String idUno = idPrimeraSesion(uno);
        String idOtro = idPrimeraSesion(otro);
        String fecha = uno.semanas().get(0).sesiones().get(0).dia().fecha().toString();
        try (Database db = DatosPrueba.abrir(dir)) {
            CicloRepo ciclos = new CicloRepo(db);
            ciclos.guardar(uno);
            ciclos.guardar(otro);
            RegistroRepo repo = new RegistroRepo(db);
            repo.importar(DatosPrueba.registro(DatosPrueba.salida("a", idUno, fecha, 1800)));
            // Un archivo del otro ciclo no borra lo del primero, ni reemplaza una salida que ya es del primero
            repo.importar(DatosPrueba.registro(DatosPrueba.salida("b", idOtro, fecha, 1500),
                    DatosPrueba.salida("a", idOtro, fecha, 999)));
            assertEquals(List.of("a"), repo.listar(7).stream().map(SalidaRegistro::id).toList());
            assertEquals(1800, repo.listar(7).get(0).segundos());
            assertEquals(List.of("b"), repo.listar(8).stream().map(SalidaRegistro::id).toList());
        }
    }

    @Test
    void regenerar_noBorraLoHecho(@TempDir Path dir) throws Exception {
        PlanGenerado plan = DatosPrueba.plan(7, 1);
        String fecha = plan.semanas().get(0).sesiones().get(0).dia().fecha().toString();
        try (Database db = DatosPrueba.abrir(dir)) {
            CicloRepo ciclos = new CicloRepo(db);
            RegistroRepo registro = new RegistroRepo(db);
            ciclos.guardar(plan);
            registro.importar(DatosPrueba.registro(
                    DatosPrueba.salida("a", idPrimeraSesion(plan), fecha, 1800),
                    DatosPrueba.salida("b", null, fecha, 1200)));
            List<SalidaRegistro> antes = registro.listar(7);
            assertEquals(2, antes.size());

            ciclos.guardar(DatosPrueba.plan(7, 2));
            assertEquals(antes, registro.listar(7));
        }
    }
}
