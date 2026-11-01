package com.running.service.calculo;

import com.running.model.PlanGenerado;
import com.running.model.Salida;
import com.running.model.SemanaPlan;
import com.running.model.SesionGenerada;
import com.running.model.TipoSalida;
import java.util.ArrayList;
import java.util.List;

/** Cambia una salida de un plan ya generado y recalcula la planilla y el balance de su semana. */
public final class EditorPlan {

    private EditorPlan() {}

    /** Los tipos que se pueden elegir al editar (todos los del menú menos la carrera). */
    public static List<TipoSalida> tiposEditables(Tablas t) {
        List<TipoSalida> tipos = new ArrayList<>();
        for (TipoSalida tipo : TipoSalida.values()) {
            if (tipo != TipoSalida.CARRERA && t.menu().containsKey(tipo)) tipos.add(tipo);
        }
        return tipos;
    }

    /** Los niveles que tiene un tipo en el menú, en orden. */
    public static List<Integer> niveles(TipoSalida tipo, Tablas t) {
        List<NivelSalida> niveles = t.menu().get(tipo);
        if (niveles == null) return List.of();
        return niveles.stream().map(NivelSalida::nivel).sorted().toList();
    }

    /**
     * La misma salida del plan, en su mismo día, con otro tipo y nivel.
     *
     * @throws IllegalArgumentException si la sesión es la carrera, el tipo es la carrera o el nivel no existe
     */
    public static SesionGenerada editar(SesionGenerada original, TipoSalida tipo, int nivel, Tablas t, Integer ritmoZ2SegKm) {
        if (original.dia().carrera() || tipo == TipoSalida.CARRERA) {
            throw new IllegalArgumentException("La carrera no se edita.");
        }
        Salida salida = MenuSalidas.armar(tipo, nivel, t, ritmoZ2SegKm);
        return new SesionGenerada(original.id(), original.dia(), salida);
    }

    /**
     * El plan con la sesión reemplazada (la que tiene el mismo id). La planilla y el balance de esa semana se
     * recalculan con sus salidas; la teoría y las otras semanas quedan como estaban.
     *
     * @throws IllegalArgumentException si el plan no tiene una sesión con ese id
     */
    public static PlanGenerado reemplazar(PlanGenerado plan, SesionGenerada nueva) {
        List<SemanaPlan> semanas = new ArrayList<>();
        boolean encontrada = false;
        for (SemanaPlan semana : plan.semanas()) {
            List<SesionGenerada> sesiones = new ArrayList<>();
            boolean aca = false;
            for (SesionGenerada s : semana.sesiones()) {
                if (s.id().equals(nueva.id())) {
                    sesiones.add(nueva);
                    aca = true;
                } else {
                    sesiones.add(s);
                }
            }
            if (!aca) {
                semanas.add(semana);
                continue;
            }
            encontrada = true;
            double planilla = sesiones.stream().mapToDouble(s -> s.salida().minutos()).sum();
            double baja = sesiones.stream().mapToDouble(s -> s.salida().minutosBaja()).sum();
            semanas.add(new SemanaPlan(semana.semana(), semana.teoria(), planilla, planilla > 0 ? baja / planilla : 0,
                    List.copyOf(sesiones)));
        }
        if (!encontrada) {
            throw new IllegalArgumentException("El plan no tiene la salida " + nueva.id());
        }
        return new PlanGenerado(plan.parametros(), List.copyOf(semanas), plan.avisos());
    }
}
