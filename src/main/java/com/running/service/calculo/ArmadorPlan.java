package com.running.service.calculo;

import com.running.model.Bloque;
import com.running.model.Distancia;
import com.running.model.PlanGenerado;
import com.running.model.RangoRitmo;
import com.running.model.SemanaPlan;
import com.running.model.SesionGenerada;
import com.running.model.Zona;
import com.running.registro.BloquePlan;
import com.running.registro.PlanArchivo;
import com.running.registro.SemanaArchivo;
import com.running.registro.SesionPlan;
import com.running.registro.ZonaPlan;
import java.util.ArrayList;
import java.util.List;

/**
 * Convierte el plan generado en el archivo {@code running-plan} para el celular. Vive en {@code service.calculo}
 * (y no en {@code registro}) porque depende del cálculo, que Android no incluye.
 */
public final class ArmadorPlan {

    private ArmadorPlan() {}

    /** {@code zonasFc}: las zonas de FC del corredor, solo como dato (vacía sin FCU). */
    public static PlanArchivo armar(long cicloId, PlanGenerado plan, List<Zona> zonasFc) {
        return armar(cicloId, plan, zonasFc, List.of(), List.of());
    }

    /** Con el calzado y los ids de las salidas ya contadas en los km de cada zapatilla. */
    public static PlanArchivo armar(long cicloId, PlanGenerado plan, List<Zona> zonasFc,
                                    List<com.running.registro.ZapatillaPlan> calzado, List<String> salidasContadas) {
        List<ZonaPlan> zonas = new ArrayList<>();
        for (Zona z : zonasFc) zonas.add(new ZonaPlan(z.numero(), z.nombre(), z.fcMin(), z.fcMax(), null));
        List<SemanaArchivo> semanas = new ArrayList<>();
        List<SesionPlan> sesiones = new ArrayList<>();
        for (SemanaPlan semana : plan.semanas()) {
            semanas.add(new SemanaArchivo(semana.semana().numero(), semana.semana().lunes().toString(),
                    semana.semana().fase().name()));
            for (SesionGenerada s : semana.sesiones()) {
                List<BloquePlan> bloques = new ArrayList<>();
                for (int i = 0; i < s.salida().bloques().size(); i++) {
                    Bloque b = s.salida().bloques().get(i);
                    RangoRitmo r = s.salida().ritmos().get(i);
                    RangoRitmo pausa = s.salida().ritmosPausa().get(i);
                    bloques.add(new BloquePlan(b.zona(), b.minutos(), b.km(), b.repeticiones(), b.zonaPausa(),
                            b.minutosPausa(), r.minSegKm(), r.maxSegKm(), pausa == null ? null : pausa.minSegKm(),
                            pausa == null ? null : pausa.maxSegKm()));
                }
                sesiones.add(new SesionPlan(s.id(), semana.semana().numero(), s.dia().numero(), s.dia().rol().name(),
                        s.dia().fecha() == null ? null : s.dia().fecha().toString(), s.salida().tipo().name(),
                        s.salida().nivel(), s.salida().minutos(), s.salida().km(), List.copyOf(bloques)));
            }
        }
        String titulo = nombre(plan.parametros().distancia()) + " · desde " + plan.parametros().inicio();
        return new PlanArchivo(PlanArchivo.FORMATO, PlanArchivo.VERSION, cicloId, titulo, List.copyOf(semanas),
                List.copyOf(zonas), List.copyOf(sesiones), calzado, salidasContadas);
    }

    static String nombre(Distancia d) {
        return switch (d) {
            case K5 -> "5K";
            case K10 -> "10K";
            case MEDIA -> "Media maratón";
            case MARATON -> "Maratón";
        };
    }
}
