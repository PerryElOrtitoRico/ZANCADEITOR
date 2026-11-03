package com.running.panel;

import com.running.model.TipoSalida;
import com.running.registro.AnotacionSesion;
import com.running.registro.PlanArchivo;
import com.running.registro.RegistroArchivo;
import com.running.registro.SalidaRegistro;
import com.running.registro.SesionPlan;
import com.running.service.analisis.Marca;
import com.running.service.analisis.Marcas;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import panel.cliente.ConexionPanel;
import panel.core.Registro;

/** Manda al panel las salidas de un registro importado. Nunca lanza ni espera a la red. */
public final class EnvioRegistro {

    private EnvioRegistro() {}

    /**
     * @param omitidas salidas que no se mandaron por no poder convertirse (sin tiempo, fecha rota)
     * @param resultados resultados de ritmo (mejores marcas) mandados
     * @param borradas salidas borradas en el celular cuyo borrado se mandó (no están en {@code enviadas})
     */
    public record Resumen(boolean panelActivo, int enviadas, int omitidas, int resultados, int noEncoladas,
                          int borradas) {
        public Resumen(boolean panelActivo, int enviadas, int omitidas, int resultados, int noEncoladas) {
            this(panelActivo, enviadas, omitidas, resultados, noEncoladas, 0);
        }
    }

    /** Panel nulo o inactivo: no manda nada. {@code plan} puede ser null (todas cuentan como extras). */
    public static Resumen enviar(ConexionPanel panel, RegistroArchivo registro, PlanArchivo plan, long ahoraMs) {
        if (panel == null || !panel.activo()) return new Resumen(false, 0, 0, 0, 0, 0);
        return enviar(panel::publicar, panel.dispositivo(), registro, plan, ahoraMs);
    }

    /** Parte común de {@code enviar}: separada para poder probar el caso en que {@code publicar} falla. */
    static Resumen enviar(Consumer<Registro> publicador, String dispositivo, RegistroArchivo registro,
                          PlanArchivo plan, long ahoraMs) {
        int enviadas = 0, omitidas = 0, resultados = 0, noEncoladas = 0, borradas = 0;
        List<SalidaRegistro> salidas = registro == null || registro.salidas() == null ? List.of()
                : registro.salidas();
        Map<String, AnotacionSesion> anotaciones = new HashMap<>();
        if (registro != null && registro.anotaciones() != null) {
            registro.anotaciones().forEach(a -> anotaciones.put(a.idPlan(), a));
        }
        Map<String, SesionPlan> sesiones = new HashMap<>();
        if (plan != null && plan.sesiones() != null) plan.sesiones().forEach(s -> sesiones.put(s.id(), s));

        for (SalidaRegistro salida : salidas) {
            try {
                SesionPlan sesion = salida == null || salida.idPlan() == null ? null : sesiones.get(salida.idPlan());
                var res = SalidaAPanel.convertir(salida, sesion,
                        salida == null ? null : anotaciones.get(salida.idPlan()), dispositivo, ahoraMs);
                if (res.registro() == null) {
                    omitidas++;
                    continue;
                }
                try {
                    publicador.accept(res.registro());
                    if (res.registro().borrado()) borradas++;
                    else enviadas++;
                } catch (RuntimeException e) {
                    noEncoladas++;
                }
            } catch (RuntimeException e) {
                omitidas++;
            }
        }
        try {
            for (Marca marca : mejoresMarcas(salidas, sesiones)) {
                try {
                    publicador.accept(SalidaAPanel.resultadoRitmo(marca, dispositivo, ahoraMs));
                    resultados++;
                } catch (RuntimeException e) {
                    noEncoladas++;
                }
            }
        } catch (RuntimeException e) {
            // los resultados son un extra: un dato raro no frena lo ya enviado
        }
        return new Resumen(true, enviadas, omitidas, resultados, noEncoladas, borradas);
    }

    /**
     * Cada vez que una salida mejora la marca de una distancia, en orden de fecha. Mismas reglas que la evolución
     * del Progreso: cuentan las salidas extra y las sesiones de carrera o tempo.
     */
    private static List<Marca> mejoresMarcas(List<SalidaRegistro> salidas, Map<String, SesionPlan> sesiones) {
        List<SalidaRegistro> candidatas = new ArrayList<>();
        for (SalidaRegistro s : salidas) {
            if (s == null || s.estaBorrada() || s.segundos() <= 0 || s.id() == null || s.inicio() == null) continue;
            if (s.idPlan() == null) {
                candidatas.add(s);
                continue;
            }
            // Con idPlan huérfano no se conoce el tipo: no entra
            SesionPlan sesion = sesiones.get(s.idPlan());
            if (sesion != null && (TipoSalida.CARRERA.name().equals(sesion.tipo())
                    || TipoSalida.TEMPO.name().equals(sesion.tipo()))) {
                candidatas.add(s);
            }
        }
        candidatas.sort(Comparator.comparing(SalidaRegistro::inicio).thenComparing(SalidaRegistro::id));
        Map<Double, Integer> mejorPorKm = new TreeMap<>();
        List<Marca> mejoras = new ArrayList<>();
        for (SalidaRegistro s : candidatas) {
            for (Marca m : Marcas.mejores(List.of(s), Marcas.DISTANCIAS)) {
                Integer anterior = mejorPorKm.get(m.km());
                if (anterior == null || m.ritmoSegKm() < anterior) {
                    mejorPorKm.put(m.km(), m.ritmoSegKm());
                    mejoras.add(m);
                }
            }
        }
        return mejoras;
    }

    /** Texto para el aviso al usuario; null si el panel no está activo. */
    public static String mensaje(Resumen r) {
        if (!r.panelActivo()) return null;
        StringBuilder sb = new StringBuilder(r.enviadas() == 1 ? "Se mandó 1 salida" : "Se mandaron " + r.enviadas()
                + " salidas").append(" al panel");
        if (r.resultados() > 0) {
            sb.append(" y ").append(r.resultados()).append(r.resultados() == 1 ? " resultado" : " resultados")
                    .append(" de ritmo");
        }
        sb.append('.');
        if (r.borradas() > 0) {
            sb.append(r.borradas() == 1 ? " Se mandó el borrado de 1 salida."
                    : " Se mandaron los borrados de " + r.borradas() + " salidas.");
        }
        if (r.omitidas() > 0) {
            sb.append(' ').append(r.omitidas()).append(r.omitidas() == 1 ? " quedó" : " quedaron")
                    .append(" sin mandar por no tener tiempo o fecha válidos.");
        }
        if (r.noEncoladas() > 0) {
            sb.append(' ').append(r.noEncoladas()).append(r.noEncoladas() == 1 ? " no se pudo" : " no se pudieron")
                    .append(" encolar.");
        }
        return sb.append(" Si el panel no responde, quedan en cola y se mandan cuando vuelva la conexión.").toString();
    }
}
