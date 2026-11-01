package com.running.service.calculo;

import com.running.model.Bloque;
import com.running.model.Distancia;
import com.running.model.PlanGenerado;
import com.running.model.SemanaPlan;
import com.running.model.SesionGenerada;
import com.running.model.Zona;
import com.running.registro.BloquePlan;
import com.running.registro.PlanArchivo;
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

    public static PlanArchivo armar(long cicloId, PlanGenerado plan, List<Zona> zonas) {
        List<ZonaPlan> zonasArchivo = new ArrayList<>();
        for (Zona z : zonas) {
            zonasArchivo.add(new ZonaPlan(z.numero(), z.nombre(), z.fcMin(), z.fcMax(), z.ritmoSegKm()));
        }
        List<SesionPlan> sesiones = new ArrayList<>();
        for (SemanaPlan semana : plan.semanas()) {
            for (SesionGenerada s : semana.sesiones()) {
                List<BloquePlan> bloques = new ArrayList<>();
                for (Bloque b : s.salida().bloques()) {
                    bloques.add(new BloquePlan(b.zona(), b.minutos(), b.km(), b.repeticiones(), b.zonaPausa(),
                            b.minutosPausa()));
                }
                sesiones.add(new SesionPlan(s.id(), s.dia().fecha().toString(), s.salida().tipo().name(),
                        semana.semana().numero(), semana.semana().fase().name(), s.salida().minutos(), bloques));
            }
        }
        String titulo = nombre(plan.parametros().distancia()) + " · carrera " + plan.parametros().carrera();
        return new PlanArchivo(PlanArchivo.FORMATO, PlanArchivo.VERSION, cicloId, titulo, zonasArchivo, sesiones);
    }

    private static String nombre(Distancia d) {
        return switch (d) {
            case K5 -> "5K";
            case K10 -> "10K";
            case MEDIA -> "Media maratón";
            case MARATON -> "Maratón";
        };
    }
}
