package com.running.service.datos;

import com.running.model.Distancia;
import com.running.model.Parametros;
import com.running.model.PlanGenerado;
import com.running.registro.RegistroArchivo;
import com.running.registro.SalidaRegistro;
import com.running.service.calculo.GeneradorPlan;
import com.running.service.calculo.Tablas;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/** Utilidades compartidas por las pruebas de los repositorios. */
final class DatosPrueba {

    static final LocalDate HOY = LocalDate.of(2026, 11, 2);

    private DatosPrueba() {}

    static Database abrir(Path dir) throws IOException, SQLException {
        return Database.abrir(dir.resolve("running.db"));
    }

    static PlanGenerado plan(long cicloId, int nivel) {
        Parametros p = new Parametros(Distancia.K10, HOY.plusWeeks(9).plusDays(6), nivel, 4, 170, HOY);
        return GeneradorPlan.generar(cicloId, p, Tablas.originales(), null);
    }

    static SalidaRegistro salida(String id, String idPlan, String fecha, int segundos) {
        return new SalidaRegistro(id, idPlan, fecha + "T08:00:00", segundos, 5000, 150, null, null, null, null,
                "manual", null);
    }

    static RegistroArchivo registro(SalidaRegistro... salidas) {
        return new RegistroArchivo(RegistroArchivo.FORMATO, RegistroArchivo.VERSION, List.of(salidas));
    }
}
