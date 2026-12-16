package com.running.app.logica;

import com.running.registro.Calzado;
import com.running.registro.PlanArchivo;
import com.running.registro.RegistroArchivo;
import com.running.registro.UsoZapatilla;
import com.running.registro.ZapatillaPlan;

import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** El desplegable de la zapatilla: las activas (las más gastadas primero), las jubiladas y «Sin zapatilla». */
public final class OpcionesZapatilla {

    /** {@code id} es null en «Sin zapatilla». */
    public record OpcionZapatilla(String id, String texto) {}

    /** Lo que muestra una tarjeta de la sección Calzado; {@code porcentaje} es null si está jubilada, {@code foto} si no tiene. */
    public record TarjetaDatos(String titulo, String usos, String km, Integer porcentaje, byte[] foto) {}

    private OpcionesZapatilla() {
    }

    /** Los km hechos de cada zapatilla del plan, por id. */
    public static Map<String, Double> kmHechos(PlanArchivo plan, RegistroArchivo registro) {
        Set<String> contadas = new HashSet<>(plan.salidasContadas());
        Map<String, Double> km = new HashMap<>();
        for (ZapatillaPlan z : plan.calzado()) km.put(z.id(), Calzado.kmHechos(z, registro.salidas(), contadas));
        return km;
    }

    /** Las activas por desgaste (km hechos / km máximos, de mayor a menor; empate por km) y después las jubiladas. */
    public static List<ZapatillaPlan> ordenadas(List<ZapatillaPlan> calzado, Map<String, Double> km) {
        Comparator<ZapatillaPlan> orden = Comparator
                .comparing((ZapatillaPlan z) -> Calzado.jubilada(km.get(z.id()), z.kmMaximos()))
                .thenComparing(z -> km.get(z.id()) / z.kmMaximos(), Comparator.reverseOrder())
                .thenComparing(z -> km.get(z.id()), Comparator.reverseOrder());
        return calzado.stream().sorted(orden).toList();
    }

    /** Vacía si el plan no trae calzado (entonces no se muestra el desplegable). */
    public static List<OpcionZapatilla> opciones(PlanArchivo plan, RegistroArchivo registro) {
        if (plan.calzado().isEmpty()) return List.of();
        Map<String, Double> km = kmHechos(plan, registro);
        List<OpcionZapatilla> res = new ArrayList<>();
        for (ZapatillaPlan z : ordenadas(plan.calzado(), km)) {
            res.add(new OpcionZapatilla(z.id(), z.marca() + " " + z.modelo()
                    + (Calzado.jubilada(km.get(z.id()), z.kmMaximos()) ? " (jubilada)" : "")));
        }
        res.add(new OpcionZapatilla(null, "Sin zapatilla"));
        return res;
    }

    /** La zapatilla que conviene ofrecer para ese tipo de sesión ({@code tipoSesion} null: salida libre); null si no hay. */
    public static String inicial(PlanArchivo plan, RegistroArchivo registro, String tipoSesion) {
        return Calzado.preseleccion(tipoSesion, plan.calzado(), kmHechos(plan, registro), registro.salidas()).orElse(null);
    }

    /** La posición de {@code id} en las opciones; un id que ya no está (o null) cae en «Sin zapatilla». */
    public static int indice(List<OpcionZapatilla> opciones, String id) {
        for (int i = 0; i < opciones.size(); i++) {
            if (id != null && id.equals(opciones.get(i).id())) return i;
        }
        return opciones.size() - 1;
    }

    /** Las tarjetas de Calzado en el mismo orden que en la PC, con los km al día (incluye las salidas que la PC aún no contó). */
    public static List<TarjetaDatos> tarjetas(PlanArchivo plan, RegistroArchivo registro) {
        Map<String, Double> km = kmHechos(plan, registro);
        List<TarjetaDatos> res = new ArrayList<>();
        for (ZapatillaPlan z : ordenadas(plan.calzado(), km)) {
            double hechos = km.get(z.id());
            String usos = z.usos().stream().map(UsoZapatilla::texto).collect(Collectors.joining(", "));
            byte[] foto = decodificar(z.fotoJpegBase64());
            res.add(new TarjetaDatos(z.marca() + " " + z.modelo(), usos,
                    Math.round(hechos) + "/" + Math.round(z.kmMaximos()) + " km",
                    Calzado.jubilada(hechos, z.kmMaximos()) ? null : Calzado.porcentaje(hechos, z.kmMaximos()), foto));
        }
        return res;
    }

    /** La foto en bytes; null si no hay o el base64 del plan está dañado (se muestra el lugar vacío). */
    private static byte[] decodificar(String base64) {
        if (base64 == null) return null;
        try {
            return Base64.getDecoder().decode(base64);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
