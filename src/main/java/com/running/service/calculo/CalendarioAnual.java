package com.running.service.calculo;

import com.running.model.Fase;
import com.running.model.PlanGenerado;
import com.running.model.SemanaPlan;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** El año visto de a meses: qué ciclos hay, en qué fase está cada mes y dónde caen las carreras. */
public final class CalendarioAnual {

    /** Un ciclo en el calendario: el texto de cada mes ({@code Base / Pico · carrera 14}; vacío si no lo toca). */
    public record Fila(long cicloId, String nombre, List<String> meses) {}

    /** La carga de una semana: teoría y planilla, en km. */
    public record PuntoCarga(long cicloId, int semana, LocalDate lunes, Fase fase, double teoriaKm, double planillaKm) {}

    private CalendarioAnual() {}

    /** Los años que tocan los ciclos, de menor a mayor. */
    public static List<Integer> anios(Map<Long, PlanGenerado> planes) {
        Set<Integer> anios = new TreeSet<>();
        for (PlanGenerado plan : planes.values()) {
            for (SemanaPlan s : plan.semanas()) {
                anios.add(s.semana().lunes().getYear());
                anios.add(s.semana().lunes().plusDays(6).getYear());
            }
            anios.add(plan.parametros().carrera().getYear());
        }
        return new ArrayList<>(anios);
    }

    /** Una fila por ciclo que toca el año, por id. */
    public static List<Fila> calendario(int anio, Map<Long, PlanGenerado> planes) {
        List<Fila> filas = new ArrayList<>();
        planes.keySet().stream().sorted().forEach(id -> {
            PlanGenerado plan = planes.get(id);
            List<String> meses = new ArrayList<>();
            boolean toca = false;
            for (int mes = 1; mes <= 12; mes++) {
                String texto = textoDelMes(plan, anio, mes);
                toca |= !texto.isEmpty();
                meses.add(texto);
            }
            if (toca) {
                filas.add(new Fila(id, Textos.ciclo(id, plan.parametros().distancia(), plan.parametros().carrera()),
                        List.copyOf(meses)));
            }
        });
        return filas;
    }

    /** Las semanas cuyo lunes cae en el año, por fecha y ciclo. */
    public static List<PuntoCarga> carga(int anio, Map<Long, PlanGenerado> planes) {
        List<PuntoCarga> puntos = new ArrayList<>();
        planes.forEach((id, plan) -> {
            for (SemanaPlan s : plan.semanas()) {
                if (s.semana().lunes().getYear() == anio) {
                    puntos.add(new PuntoCarga(id, s.semana().numero(), s.semana().lunes(), s.semana().fase(),
                            s.teoriaKm(), s.planillaKm()));
                }
            }
        });
        puntos.sort(Comparator.comparing(PuntoCarga::lunes).thenComparing(PuntoCarga::cicloId));
        return puntos;
    }

    private static String textoDelMes(PlanGenerado plan, int anio, int mes) {
        LocalDate primero = LocalDate.of(anio, mes, 1);
        LocalDate ultimo = primero.withDayOfMonth(primero.lengthOfMonth());
        Set<Fase> fases = new LinkedHashSet<>();
        for (SemanaPlan s : plan.semanas()) {
            LocalDate lunes = s.semana().lunes();
            if (!lunes.isAfter(ultimo) && !lunes.plusDays(6).isBefore(primero)) fases.add(s.semana().fase());
        }
        List<String> nombres = fases.stream().map(Textos::nombre).toList();
        String texto = String.join(" / ", nombres);
        LocalDate carrera = plan.parametros().carrera();
        if (!carrera.isBefore(primero) && !carrera.isAfter(ultimo)) {
            texto += (texto.isEmpty() ? "" : " · ") + "carrera " + carrera.getDayOfMonth();
        }
        return texto;
    }
}
