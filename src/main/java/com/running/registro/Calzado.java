package com.running.registro;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Cuentas del calzado: km hechos, jubilación y zapatilla preseleccionada. */
public final class Calzado {
    private Calzado() {
    }

    /** Km base más los de las salidas no borradas con esa zapatilla que la PC todavía no contó. */
    public static double kmHechos(ZapatillaPlan z, List<SalidaRegistro> salidas, Set<String> contadas) {
        double metros = 0;
        for (SalidaRegistro s : salidas) {
            if (!s.estaBorrada() && z.id().equals(s.idZapatilla()) && !contadas.contains(s.id())) {
                metros += s.metros();
            }
        }
        return z.kmBase() + metros / 1000.0;
    }

    public static boolean jubilada(double kmHechos, double kmMaximos) {
        return kmHechos >= kmMaximos;
    }

    public static int porcentaje(double kmHechos, double kmMaximos) {
        return (int) Math.min(100, Math.round(kmHechos * 100.0 / kmMaximos));
    }

    /** La zapatilla a ofrecer para una sesión ({@code tipoSesion} null si es una salida libre); vacío si no hay activas. */
    public static Optional<String> preseleccion(String tipoSesion, List<ZapatillaPlan> zapatillas,
                                                Map<String, Double> kmHechos, List<SalidaRegistro> salidas) {
        List<ZapatillaPlan> activas = zapatillas.stream()
                .filter(z -> !jubilada(kmHechos.getOrDefault(z.id(), z.kmBase()), z.kmMaximos())).toList();
        Optional<UsoZapatilla> uso = UsoZapatilla.deTipo(tipoSesion);
        List<ZapatillaPlan> conUso = uso.isEmpty() ? List.of()
                : activas.stream().filter(z -> z.usos().contains(uso.get())).toList();
        for (List<ZapatillaPlan> grupo : List.of(conUso, activas)) {
            Optional<ZapatillaPlan> ultima = grupo.stream().filter(z -> ultimoUso(z, salidas) != null)
                    .max(Comparator.comparing(z -> ultimoUso(z, salidas)));
            if (ultima.isPresent()) return ultima.map(ZapatillaPlan::id);
            if (grupo == conUso && !conUso.isEmpty()) return Optional.of(conUso.get(0).id());
        }
        return activas.stream().findFirst().map(ZapatillaPlan::id);
    }

    private static String ultimoUso(ZapatillaPlan z, List<SalidaRegistro> salidas) {
        return salidas.stream().filter(s -> !s.estaBorrada() && z.id().equals(s.idZapatilla()))
                .map(SalidaRegistro::inicio).max(Comparator.naturalOrder()).orElse(null);
    }
}
