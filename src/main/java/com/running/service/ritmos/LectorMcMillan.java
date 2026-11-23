package com.running.service.ritmos;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.running.model.PerfilVelocidad;
import com.running.model.RangoRitmo;
import com.running.model.RitmosMcMillan;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Lee el PDF que guarda el navegador desde la calculadora de McMillan (dashboard → saved). */
public final class LectorMcMillan {

    private static final String RITMO = "(\\d{1,2}:\\d{2})";
    /** Etiqueta de McMillan (regex) → clave y nombre para los mensajes. El texto trae la etiqueta pegada al número. */
    private static final Object[][] ETIQUETAS = {
            {"Recovery Jogs", RitmosMcMillan.RECOVERY},
            {"Easy Runs", RitmosMcMillan.EASY},
            {"Long Runs", RitmosMcMillan.LONG},
            {"Bakken/Norwegian", RitmosMcMillan.BAKKEN},
            {"Steady-State Runs", RitmosMcMillan.STEADY},
            {"Tempo Runs", RitmosMcMillan.TEMPO},
            {"Tempo Intervals", RitmosMcMillan.TEMPO_INTERVALS},
            {"Cruise Intervals", RitmosMcMillan.CRUISE},
            {"Threshold \\(vLT\\)", RitmosMcMillan.THRESHOLD},
            {"Critical Velocity \\(CV\\)", RitmosMcMillan.CV},
            {"VO ?₂ ?Max(?: \\(vVO ?₂ ?Max\\))?", RitmosMcMillan.VO2MAX},
            {"Goal", RitmosMcMillan.GOAL},
    };
    private static final Pattern FILA_DISTANCIA = Pattern.compile("^\\s*(\\d+)m\\s+" + RITMO + "\\s*-\\s*" + RITMO);
    private static final String[][] OBLIGATORIAS = {
            {RitmosMcMillan.RECOVERY, "Recovery Jogs"}, {RitmosMcMillan.EASY, "Easy Runs"},
            {RitmosMcMillan.LONG, "Long Runs"}, {RitmosMcMillan.TEMPO, "Tempo Runs"},
            {RitmosMcMillan.CRUISE, "Cruise Intervals"},
    };
    private static final int[] SPEED_OBLIGATORIAS = {400, 1000, 1200};

    private LectorMcMillan() {}

    public static RitmosMcMillan leer(Path pdf, LocalDate hoy) {
        return leerTexto(texto(pdf), hoy);
    }

    /** El texto de todas las páginas del PDF, unidas por saltos de línea. */
    static String texto(Path pdf) {
        try {
            PdfReader reader = new PdfReader(pdf.toString());
            try {
                PdfTextExtractor extractor = new PdfTextExtractor(reader);
                StringBuilder sb = new StringBuilder();
                for (int i = 1; i <= reader.getNumberOfPages(); i++) sb.append(extractor.getTextFromPage(i)).append('\n');
                return sb.toString();
            } finally {
                reader.close();
            }
        } catch (IOException | RuntimeException e) {
            throw new McMillanInvalidoException("No se pudo leer el PDF: " + e.getMessage(), e);
        }
    }

    public static RitmosMcMillan leerTexto(String texto, LocalDate hoy) {
        if (!texto.contains("Training Paces")) {
            throw new McMillanInvalidoException("El archivo no parece un PDF de la calculadora de McMillan "
                    + "(guardalo desde mcmillanrunning.com → dashboard → saved).");
        }
        if (!texto.contains("/km") && !texto.contains("/\nkm") && !texto.contains("/ km")) {
            throw new McMillanInvalidoException("El PDF no tiene los ritmos en min/km: en McMillan elegí kilómetros "
                    + "antes de guardarlo.");
        }
        Map<String, RangoRitmo> entrenamiento = new LinkedHashMap<>();
        Map<PerfilVelocidad, Map<Integer, RangoRitmo>> speed = new EnumMap<>(PerfilVelocidad.class);
        Map<PerfilVelocidad, Map<Integer, RangoRitmo>> sprint = new EnumMap<>(PerfilVelocidad.class);
        Map<PerfilVelocidad, Map<Integer, RangoRitmo>> seccion = null;
        PerfilVelocidad perfil = null;
        String origen = null;
        String objetivo = null;
        String esperando = null;

        for (String linea : texto.split("\\R")) {
            String l = linea.strip();
            if (l.isEmpty()) continue;
            if (esperando != null && l.contains("km ·")) {
                if (esperando.equals("FROM")) origen = l; else objetivo = l;
                esperando = null;
                continue;
            }
            if (l.equals("GOAL") || l.equals("FROM")) {
                esperando = l;
                continue;
            }
            if (l.startsWith("Speed Paces")) { seccion = speed; perfil = null; continue; }
            if (l.startsWith("Sprint Paces")) { seccion = sprint; perfil = null; continue; }
            if (l.startsWith("ENDURANCE MONSTER")) { perfil = PerfilVelocidad.ENDURANCE_MONSTER; continue; }
            if (l.startsWith("SPEEDSTER")) { perfil = PerfilVelocidad.SPEEDSTER; continue; }
            Matcher fila = FILA_DISTANCIA.matcher(l);
            if (fila.find()) {
                if (seccion != null && perfil != null) {
                    seccion.computeIfAbsent(perfil, p -> new TreeMap<>())
                            .put(Integer.parseInt(fila.group(1)), rango(fila.group(2), fila.group(3)));
                }
                continue;
            }
            for (Object[] e : ETIQUETAS) {
                Matcher m = Pattern.compile("^" + e[0] + "\\s*" + RITMO + "(?:\\s*-\\s*" + RITMO + ")?").matcher(l);
                if (m.find()) {
                    String max = m.group(2) != null ? m.group(2) : m.group(1);
                    entrenamiento.putIfAbsent((String) e[1], rango(m.group(1), max));
                    break;
                }
            }
        }

        List<String> faltan = new ArrayList<>();
        for (String[] o : OBLIGATORIAS) if (!entrenamiento.containsKey(o[0])) faltan.add(o[1]);
        for (PerfilVelocidad p : PerfilVelocidad.values()) {
            for (int metros : SPEED_OBLIGATORIAS) {
                if (!speed.getOrDefault(p, Map.of()).containsKey(metros)) {
                    faltan.add("Speed " + metros + " m (" + nombre(p) + ")");
                }
            }
        }
        if (!faltan.isEmpty()) {
            throw new McMillanInvalidoException("Al PDF le falta: " + String.join(", ", faltan) + ".");
        }
        return new RitmosMcMillan(Map.copyOf(entrenamiento), copia(speed), copia(sprint), origen, objetivo, hoy);
    }

    public static String nombre(PerfilVelocidad p) {
        return p == PerfilVelocidad.SPEEDSTER ? "Speedster" : "Endurance Monster";
    }

    private static Map<PerfilVelocidad, Map<Integer, RangoRitmo>> copia(Map<PerfilVelocidad, Map<Integer, RangoRitmo>> m) {
        Map<PerfilVelocidad, Map<Integer, RangoRitmo>> r = new EnumMap<>(PerfilVelocidad.class);
        m.forEach((k, v) -> r.put(k, Map.copyOf(v)));
        return Map.copyOf(r);
    }

    private static RangoRitmo rango(String min, String max) {
        return new RangoRitmo(segundos(min), segundos(max));
    }

    private static int segundos(String mmss) {
        String[] p = mmss.split(":");
        return Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]);
    }
}
