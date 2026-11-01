package com.running.app.logica;

import com.running.registro.PlanArchivo;
import com.running.registro.RegistroArchivo;
import com.running.registro.SalidaRegistro;
import com.running.registro.SesionPlan;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Las opciones del desplegable «¿a qué sesión corresponde?»: la propuesta, las demás de la semana y «Salida extra». */
public final class OpcionesSalida {

    /** {@code sesion} es null en «Salida extra». */
    public record Opcion(SesionPlan sesion, String texto, boolean ocupada) {}

    private OpcionesSalida() {
    }

    public static List<Opcion> armar(PlanArchivo plan, RegistroArchivo registro, String fechaIso, SesionPlan propuesta) {
        return armar(plan, registro, fechaIso, propuesta, null);
    }

    /**
     * @param idPropio id de la salida que se está cargando (si ya estaba en el registro, no cuenta como ocupante)
     */
    public static List<Opcion> armar(PlanArchivo plan, RegistroArchivo registro, String fechaIso, SesionPlan propuesta,
                                     String idPropio) {
        int semana = propuesta != null ? propuesta.semana() : Sesiones.semanaDe(plan, LocalDate.parse(fechaIso.substring(0, 10)));
        List<SesionPlan> orden = new ArrayList<>();
        if (propuesta != null) orden.add(propuesta);
        for (SesionPlan s : Sesiones.deSemana(plan, semana)) {
            if (propuesta == null || !s.id().equals(propuesta.id())) orden.add(s);
        }
        List<Opcion> res = new ArrayList<>();
        for (SesionPlan s : orden) {
            boolean ocupada = false;
            for (SalidaRegistro x : registro.salidas()) {
                if (!x.estaBorrada() && s.id().equals(x.idPlan()) && !x.id().equals(idPropio)) ocupada = true;
            }
            String texto = TextosSesion.lineaDia(s) + (propuesta != null && s.id().equals(propuesta.id()) ? " (propuesta)" : "")
                    + (ocupada ? " (ya tiene una salida)" : "");
            res.add(new Opcion(s, texto, ocupada));
        }
        res.add(new Opcion(null, "Salida extra (sin sesión del plan)", false));
        return res;
    }

    /** Qué opción queda elegida al abrir: la propuesta, o «Salida extra» si no hay. */
    public static int indiceInicial(List<Opcion> opciones, SesionPlan propuesta) {
        if (propuesta != null) {
            for (int i = 0; i < opciones.size(); i++) {
                Opcion o = opciones.get(i);
                if (o.sesion() != null && o.sesion().id().equals(propuesta.id())) return i;
            }
        }
        return opciones.size() - 1;
    }
}
