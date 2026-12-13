package com.running.service.calculo;

import com.running.model.PerfilVelocidad;
import com.running.model.PlanGenerado;
import com.running.model.RitmosMcMillan;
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
    public static SesionGenerada editar(SesionGenerada original, TipoSalida tipo, int nivel, Tablas t, RitmosMcMillan r,
                                        PerfilVelocidad perfil) {
        if (original.dia().rol() == RolDia.CARRERA || tipo == TipoSalida.CARRERA) {
            throw new IllegalArgumentException("La carrera no se edita.");
        }
        return new SesionGenerada(original.id(), original.dia(), MenuSalidas.armar(tipo, nivel, t, r, perfil));
    }

    /**
     * El plan con la sesión reemplazada (la del mismo id). Se recalculan la planilla y el balance de esa semana; la
     * teoría y las otras semanas quedan como estaban.
     */
    public static PlanGenerado reemplazar(PlanGenerado plan, SesionGenerada nueva) {
        List<SemanaPlan> semanas = new ArrayList<>();
        boolean encontrada = false;
        for (SemanaPlan semana : plan.semanas()) {
            if (semana.sesiones().stream().noneMatch(s -> s.id().equals(nueva.id()))) {
                semanas.add(semana);
                continue;
            }
            encontrada = true;
            List<SesionGenerada> sesiones = semana.sesiones().stream()
                    .map(s -> s.id().equals(nueva.id()) ? nueva : s).toList();
            semanas.add(recalcular(semana, sesiones));
        }
        if (!encontrada) throw new IllegalArgumentException("El plan no tiene la salida " + nueva.id());
        return new PlanGenerado(plan.parametros(), List.copyOf(semanas), plan.avisos());
    }

    /** La semana con esas sesiones, con planilla y balance recalculados (la carrera no cuenta). */
    public static SemanaPlan recalcular(SemanaPlan semana, List<SesionGenerada> sesiones) {
        double km = 0;
        double minutos = 0;
        double baja = 0;
        for (SesionGenerada s : sesiones) {
            if (s.dia().rol() == RolDia.CARRERA) continue;
            Salida x = s.salida();
            km += x.km();
            minutos += x.minutos();
            baja += x.minutosBaja();
        }
        return new SemanaPlan(semana.semana(), semana.teoriaKm(), km, minutos > 0 ? baja / minutos : 0,
                List.copyOf(sesiones), semana.tipo());
    }
}
