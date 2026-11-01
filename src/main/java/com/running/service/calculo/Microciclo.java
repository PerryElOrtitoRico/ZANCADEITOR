package com.running.service.calculo;

import com.running.model.Parametros;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** Reparte la carga de una semana entre sus días de entrenamiento. */
public final class Microciclo {

    private static final int MARTES = 1;
    private static final int VIERNES = 4;
    private static final int DOMINGO = 6;

    private Microciclo() {}

    /**
     * Devuelve solo los días con entrenamiento, en orden. Martes y viernes son duros (si están activos) y el
     * domingo es el largo. La carga se reparte según {@code repartoDias}, normalizado entre todos los días
     * activos de la semana. En la semana de la carrera el reparto es el mismo que sin carrera: los días previos
     * conservan su parte, el día de la carrera es la carrera (0 minutos) y la parte de ese día y de los
     * posteriores se descarta (no se redistribuye).
     */
    public static List<DiaPlan> repartir(Semana s, int minutosSemana, Parametros p, Tablas t) {
        List<Integer> descansos = t.descansos().get(p.dias());
        if (descansos == null) {
            throw new IllegalArgumentException("No hay descansos para " + p.dias() + " días");
        }
        int diaCarrera = -1;
        LocalDate domingo = s.lunes().plusDays(6);
        if (!p.carrera().isBefore(s.lunes()) && !p.carrera().isAfter(domingo)) {
            diaCarrera = (int) ChronoUnit.DAYS.between(s.lunes(), p.carrera());
        }

        double total = 0;
        for (int d = 0; d < 7; d++) {
            if (!descansos.contains(d)) total += t.repartoDias()[d];
        }

        List<DiaPlan> plan = new ArrayList<>();
        for (int d = 0; d < 7; d++) {
            if (descansos.contains(d)) continue;
            if (diaCarrera >= 0 && d >= diaCarrera) continue;
            double minutos = minutosSemana * t.repartoDias()[d] / total;
            plan.add(new DiaPlan(s.lunes().plusDays(d), minutos, d == MARTES || d == VIERNES, d == DOMINGO, false));
        }
        if (diaCarrera >= 0) {
            plan.add(new DiaPlan(s.lunes().plusDays(diaCarrera), 0, false, false, true));
        }
        return List.copyOf(plan);
    }
}
