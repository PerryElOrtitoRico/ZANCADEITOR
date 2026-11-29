package com.running.registro;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.ErrorHandler;
import org.xml.sax.SAXParseException;

/**
 * Lee el TCX que exporta Mi Fitness (una vuelta de resumen) y también los TCX estándar con varias vueltas y puntos
 * (RunnerUp, Garmin): además del resumen guarda el detalle (vueltas, desnivel, pausas, FC máxima, cadencia, nota).
 */
public final class LectorTcx {

    private LectorTcx() {}

    public static ActividadTcx leer(byte[] contenido) throws TcxInvalidoException {
        return leer(contenido, ZoneId.systemDefault());
    }

    /** Como {@link #leer(byte[])}; {@code zona} es la de la hora local de {@code inicio} (los tests la fijan). */
    static ActividadTcx leer(byte[] contenido, ZoneId zona) throws TcxInvalidoException {
        if (contenido == null || contenido.length == 0) {
            throw new TcxInvalidoException("El archivo está vacío.");
        }
        if (noEsUtf8(contenido)) {
            throw new TcxInvalidoException("El archivo no está codificado en UTF-8 (¿UTF-16?) y no se lee.");
        }
        // Se rechaza antes de parsear: Android no admite las mismas opciones de seguridad que la PC.
        if (new String(contenido, StandardCharsets.UTF_8).toUpperCase(Locale.ROOT).contains("<!DOCTYPE")) {
            throw new TcxInvalidoException("El archivo trae una declaración DOCTYPE y no se lee por seguridad.");
        }
        Document doc;
        try {
            DocumentBuilderFactory fabrica = DocumentBuilderFactory.newInstance();
            fabrica.setNamespaceAware(true);
            // Cada opción en su propio intento: Android no admite todas y lo no soportado se ignora.
            try { fabrica.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true); } catch (Exception | Error ignorada) { }
            try { fabrica.setFeature("http://xml.org/sax/features/external-general-entities", false); } catch (Exception | Error ignorada) { }
            try { fabrica.setFeature("http://xml.org/sax/features/external-parameter-entities", false); } catch (Exception | Error ignorada) { }
            try { fabrica.setExpandEntityReferences(false); } catch (Exception | Error ignorada) { }
            DocumentBuilder constructor = fabrica.newDocumentBuilder();
            constructor.setErrorHandler(new ErrorHandler() {
                public void warning(SAXParseException e) {}
                public void error(SAXParseException e) throws SAXParseException { throw e; }
                public void fatalError(SAXParseException e) throws SAXParseException { throw e; }
            });
            doc = constructor.parse(new ByteArrayInputStream(contenido));
        } catch (Exception e) {
            throw new TcxInvalidoException("El archivo no es un TCX válido (no es XML legible).", e);
        }

        Element actividad = primero(doc.getDocumentElement(), "Activity");
        if (actividad == null) {
            throw new TcxInvalidoException("El archivo no es un TCX: no tiene una actividad.");
        }
        List<Element> vueltas = hijos(actividad, "Lap");
        if (vueltas.isEmpty()) {
            throw new TcxInvalidoException("El TCX no tiene ninguna vuelta.");
        }

        double segundos = 0;
        double metros = 0;
        double fcPorTiempo = 0;
        double segundosConFc = 0;
        double calVueltas = 0;
        boolean hayCalVueltas = false;
        double pasos = 0;
        boolean hayPasos = false;
        for (Element v : vueltas) {
            Double t = numero(hijo(v, "TotalTimeSeconds"));
            Double d = numero(hijo(v, "DistanceMeters"));
            if (t != null) segundos += t;
            if (d != null) metros += d;
            Double fc = fcDeVuelta(v);
            if (fc != null && t != null && t > 0) {
                fcPorTiempo += fc * t;
                segundosConFc += t;
            }
            Double cal = numero(hijo(v, "Calories"));
            if (cal != null) {
                calVueltas += cal;
                hayCalVueltas = true;
            }
            Double p = numero(hijo(v, "Steps"));
            if (p != null) {
                pasos += p;
                hayPasos = true;
            }
        }
        long segundosRedondeados = Math.round(segundos);
        long metrosRedondeados = Math.round(metros);
        if (segundosRedondeados <= 0 || segundosRedondeados > Integer.MAX_VALUE) {
            throw new TcxInvalidoException("El TCX no trae el tiempo de la actividad.");
        }
        if (metrosRedondeados <= 0 || metrosRedondeados > Integer.MAX_VALUE) {
            throw new TcxInvalidoException("El TCX no trae la distancia de la actividad.");
        }
        Element idEl = hijo(actividad, "Id");
        String id = idEl == null ? "" : idEl.getTextContent().trim();
        if (id.length() < 10) {
            throw new TcxInvalidoException("El TCX no trae el Id (fecha y hora de inicio) de la actividad.");
        }
        String inicio = inicioLocal(id, zona);
        try {
            java.time.LocalDate.parse(inicio.substring(0, 10));
        } catch (java.time.format.DateTimeParseException e) {
            throw new TcxInvalidoException("El Id del TCX (" + id + ") no empieza con una fecha válida AAAA-MM-DD.");
        }
        Double calActividad = numero(hijo(actividad, "Calories"));
        Integer calorias = calActividad != null ? (Integer) (int) Math.round(calActividad)
                : hayCalVueltas ? (Integer) (int) Math.round(calVueltas) : null;
        Integer fcMedia = segundosConFc > 0 ? (Integer) (int) Math.round(fcPorTiempo / segundosConFc) : null;
        Integer cantidadPasos = hayPasos ? (Integer) (int) Math.round(pasos) : null;
        DetalleTcx detalle = detalle(actividad, vueltas, zona);
        return new ActividadTcx(id, inicio, (int) segundosRedondeados, (int) metrosRedondeados, fcMedia, calorias,
                cantidadPasos, detalle.estaVacio() ? null : detalle);
    }

    /** Un punto del recorrido; lo que no trae queda en null. */
    private record Punto(java.time.Instant hora, Double altitud, Integer fc, Integer cadencia) {}

    /** Puntos de la mediana móvil de la altura (unos 30 s con un punto por segundo). */
    private static final int VENTANA_MEDIANA = 31;
    /** Cambio mínimo de altura que cuenta como subida o bajada, para no sumar el ruido del GPS. */
    private static final double UMBRAL_DESNIVEL_M = 3;
    /** Un corte entre dos puntos de esta duración o más se cuenta como pausa. */
    private static final long PAUSA_MINIMA_S = 3;

    private static DetalleTcx detalle(Element actividad, List<Element> vueltas, ZoneId zona) {
        Element creador = hijo(actividad, "Creator");
        List<VueltaTcx> lista = new ArrayList<>();
        List<Punto> todos = new ArrayList<>();
        List<Integer> vueltaDe = new ArrayList<>();
        List<List<Punto>> puntosPorVuelta = new ArrayList<>();
        for (int i = 0; i < vueltas.size(); i++) {
            List<Punto> puntos = puntos(vueltas.get(i));
            puntosPorVuelta.add(puntos);
            todos.addAll(puntos);
            for (int k = 0; k < puntos.size(); k++) vueltaDe.add(i);
        }
        int[][] desniveles = desnivel(todos, vueltaDe, vueltas.size());
        Integer subida = null, bajada = null, fcMax = null;
        for (int i = 0; i < vueltas.size(); i++) {
            Element v = vueltas.get(i);
            List<Punto> puntos = puntosPorVuelta.get(i);
            int[] desnivel = desniveles == null ? null : desniveles[i];
            Integer fcMaxVuelta = entero(valor(hijo(v, "MaximumHeartRateBpm")));
            if (fcMaxVuelta == null) fcMaxVuelta = maximo(puntos);
            Integer cadencia = entero(numero(hijo(v, "Cadence")));
            if (cadencia == null) cadencia = entero(numero(primero(v, "AvgRunCadence")));
            if (cadencia == null) cadencia = cadenciaMedia(puntos);
            if (desnivel != null) {
                subida = (subida == null ? 0 : subida) + desnivel[0];
                bajada = (bajada == null ? 0 : bajada) + desnivel[1];
            }
            if (fcMaxVuelta != null && (fcMax == null || fcMaxVuelta > fcMax)) fcMax = fcMaxVuelta;
            String inicio = texto(v.getAttribute("StartTime"));
            Double t = numero(hijo(v, "TotalTimeSeconds"));
            Double d = numero(hijo(v, "DistanceMeters"));
            lista.add(new VueltaTcx(inicio == null ? null : inicioLocal(inicio, zona), t == null ? 0 : (int) Math.round(t),
                    d == null ? 0 : (int) Math.round(d), texto(hijo(v, "Intensity")), entero(fcDeVuelta(v)), fcMaxVuelta,
                    cadencia, desnivel == null ? null : desnivel[0], desnivel == null ? null : desnivel[1]));
        }
        Integer segundosTotales = null, pausas = null;
        List<java.time.Instant> horas = todos.stream().map(Punto::hora).filter(java.util.Objects::nonNull)
                .collect(java.util.stream.Collectors.toList());
        if (horas.size() >= 2) {
            segundosTotales = (int) java.time.Duration.between(horas.get(0), horas.get(horas.size() - 1)).getSeconds();
            int cortes = 0;
            for (int i = 1; i < horas.size(); i++) {
                if (java.time.Duration.between(horas.get(i - 1), horas.get(i)).getSeconds() >= PAUSA_MINIMA_S) cortes++;
            }
            pausas = cortes;
        }
        return new DetalleTcx(texto(actividad.getAttribute("Sport")), creador == null ? null : texto(hijo(creador, "Name")),
                texto(hijo(actividad, "Notes")), segundosTotales, pausas, subida, bajada, fcMax, cadenciaMedia(todos),
                lista.size() > 1 ? lista : List.of());
    }

    private static List<Punto> puntos(Element vuelta) {
        List<Punto> lista = new ArrayList<>();
        for (Element p : descendientes(vuelta, "Trackpoint")) {
            java.time.Instant hora;
            try {
                Element h = hijo(p, "Time");
                hora = h == null ? null : OffsetDateTime.parse(h.getTextContent().trim()).toInstant();
            } catch (DateTimeParseException e) {
                hora = null;
            }
            Integer cadencia = entero(numero(hijo(p, "Cadence")));
            if (cadencia == null) cadencia = entero(numero(primero(p, "RunCadence")));
            lista.add(new Punto(hora, numero(hijo(p, "AltitudeMeters")), entero(valor(hijo(p, "HeartRateBpm"))), cadencia));
        }
        return lista;
    }

    /**
     * Subida y bajada en metros de cada vuelta, calculadas sobre toda la actividad (null si no hay altitudes). Cada
     * altura se reemplaza por la mediana de los {@link #VENTANA_MEDIANA} puntos que la rodean, así un salto falso del
     * GPS más corto que media ventana no cuenta; después solo suman los cambios de {@link #UMBRAL_DESNIVEL_M} o más, en
     * la vuelta del punto donde se completan.
     */
    private static int[][] desnivel(List<Punto> puntos, List<Integer> vueltaDe, int cantidadVueltas) {
        List<Double> alturas = new ArrayList<>();
        List<Integer> vueltaDeAltura = new ArrayList<>();
        for (int i = 0; i < puntos.size(); i++) {
            if (puntos.get(i).altitud() == null) continue;
            alturas.add(puntos.get(i).altitud());
            vueltaDeAltura.add(vueltaDe.get(i));
        }
        if (alturas.isEmpty()) return null;
        double[][] suma = new double[cantidadVueltas][2];
        Double referencia = null;
        int medio = VENTANA_MEDIANA / 2;
        for (int i = 0; i < alturas.size(); i++) {
            double[] ventana = alturas.subList(Math.max(0, i - medio), Math.min(alturas.size(), i + medio + 1))
                    .stream().mapToDouble(Double::doubleValue).sorted().toArray();
            double h = ventana[ventana.length / 2];
            double[] vuelta = suma[vueltaDeAltura.get(i)];
            if (referencia == null) {
                referencia = h;
            } else if (h - referencia >= UMBRAL_DESNIVEL_M) {
                vuelta[0] += h - referencia;
                referencia = h;
            } else if (referencia - h >= UMBRAL_DESNIVEL_M) {
                vuelta[1] += referencia - h;
                referencia = h;
            }
        }
        int[][] res = new int[cantidadVueltas][];
        for (int i = 0; i < cantidadVueltas; i++) {
            res[i] = new int[]{(int) Math.round(suma[i][0]), (int) Math.round(suma[i][1])};
        }
        return res;
    }

    /** Media de las cadencias mayores que cero, si cubren al menos la mitad de los puntos; si no, son sueltas y no sirven. */
    private static Integer cadenciaMedia(List<Punto> puntos) {
        List<Integer> validas = puntos.stream().map(Punto::cadencia).filter(c -> c != null && c > 0)
                .collect(java.util.stream.Collectors.toList());
        if (validas.isEmpty() || validas.size() * 2 < puntos.size()) return null;
        return (int) Math.round(validas.stream().mapToInt(Integer::intValue).average().orElse(0));
    }

    private static Integer maximo(List<Punto> puntos) {
        return puntos.stream().map(Punto::fc).filter(f -> f != null && f > 0).max(Integer::compare).orElse(null);
    }

    /** Un {@code <X><Value>n</Value></X>} o un {@code <X>n</X>} directo. */
    private static Double valor(Element e) {
        if (e == null) return null;
        Double v = numero(hijo(e, "Value"));
        return v != null ? v : numero(e);
    }

    private static Integer entero(Double v) {
        return v == null || v <= 0 ? null : (Integer) (int) Math.round(v);
    }

    private static String texto(Element e) {
        return e == null ? null : texto(e.getTextContent());
    }

    private static String texto(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

    /**
     * El Id del TCX trae la hora en UTC ("…Z"): se pasa a la hora local, si no una salida a las 21:30 quedaría con la
     * fecha del día siguiente. Un Id sin zona horaria se toma como ya local y queda igual.
     */
    static String inicioLocal(String id, ZoneId zona) {
        try {
            return OffsetDateTime.parse(id).atZoneSameInstant(zona).toLocalDateTime().truncatedTo(ChronoUnit.SECONDS)
                    .format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        } catch (DateTimeParseException e) {
            return id;
        }
    }

    /** UTF-16 (con BOM o con bytes nulos al principio) esquivaría el chequeo de DOCTYPE. */
    private static boolean noEsUtf8(byte[] c) {
        if (c.length >= 2 && ((c[0] == (byte) 0xFE && c[1] == (byte) 0xFF) || (c[0] == (byte) 0xFF && c[1] == (byte) 0xFE))) {
            return true;
        }
        for (int i = 0; i < Math.min(200, c.length); i++) {
            if (c[i] == 0) return true;
        }
        return false;
    }

    /** FC de una vuelta: el AverageHeartRateBpm estándar (con Value) o el HeartRateBpm directo de Mi Fitness. */
    private static Double fcDeVuelta(Element vuelta) {
        Element media = hijo(vuelta, "AverageHeartRateBpm");
        if (media != null) {
            Double v = numero(hijo(media, "Value"));
            if (v == null) v = numero(media);
            if (v != null && v > 0) return v;
        }
        Element directo = hijo(vuelta, "HeartRateBpm");
        if (directo != null) {
            Double v = numero(hijo(directo, "Value"));
            if (v == null) v = numero(directo);
            if (v != null && v > 0) return v;
        }
        return null;
    }

    private static Double numero(Element e) {
        if (e == null) return null;
        try {
            double v = Double.parseDouble(e.getTextContent().trim());
            return Double.isFinite(v) ? v : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static Element hijo(Element padre, String nombre) {
        for (Node n = padre.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n instanceof Element e && nombre.equals(e.getLocalName())) return e;
        }
        return null;
    }

    private static List<Element> hijos(Element padre, String nombre) {
        List<Element> lista = new ArrayList<>();
        for (Element e : descendientes(padre, nombre)) {
            if (e.getParentNode() == padre) lista.add(e);
        }
        return lista;
    }

    private static Element primero(Element raiz, String nombre) {
        List<Element> l = descendientes(raiz, nombre);
        return l.isEmpty() ? null : l.get(0);
    }

    private static List<Element> descendientes(Element raiz, String nombre) {
        List<Element> lista = new ArrayList<>();
        var nodos = raiz.getElementsByTagNameNS("*", nombre);
        for (int i = 0; i < nodos.getLength(); i++) lista.add((Element) nodos.item(i));
        return lista;
    }
}
