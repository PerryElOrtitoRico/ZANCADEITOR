package com.running.registro;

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

/** Lee el TCX que exporta Mi Fitness (una vuelta de resumen) y también los TCX estándar con varias vueltas. */
public final class LectorTcx {

    private LectorTcx() {}

    public static ActividadTcx leer(byte[] contenido) throws TcxInvalidoException {
        if (contenido == null || contenido.length == 0) {
            throw new TcxInvalidoException("El archivo está vacío.");
        }
        // Se rechaza antes de parsear: Android no admite las mismas opciones de seguridad que la PC.
        if (new String(contenido, StandardCharsets.UTF_8).toUpperCase(Locale.ROOT).contains("<!DOCTYPE")) {
            throw new TcxInvalidoException("El archivo trae una declaración DOCTYPE y no se lee por seguridad.");
        }
        Document doc;
        try {
            DocumentBuilderFactory fabrica = DocumentBuilderFactory.newInstance();
            fabrica.setNamespaceAware(true);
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
        if (segundos <= 0) {
            throw new TcxInvalidoException("El TCX no trae el tiempo de la actividad.");
        }
        if (metros <= 0) {
            throw new TcxInvalidoException("El TCX no trae la distancia de la actividad.");
        }
        Element idEl = hijo(actividad, "Id");
        String id = idEl == null ? "" : idEl.getTextContent().trim();
        if (id.length() < 10) {
            throw new TcxInvalidoException("El TCX no trae el Id (fecha y hora de inicio) de la actividad.");
        }
        Double calActividad = numero(hijo(actividad, "Calories"));
        Integer calorias = calActividad != null ? (Integer) (int) Math.round(calActividad)
                : hayCalVueltas ? (Integer) (int) Math.round(calVueltas) : null;
        Integer fcMedia = segundosConFc > 0 ? (Integer) (int) Math.round(fcPorTiempo / segundosConFc) : null;
        Integer cantidadPasos = hayPasos ? (Integer) (int) Math.round(pasos) : null;
        return new ActividadTcx(id, id, (int) Math.round(segundos), (int) Math.round(metros), fcMedia, calorias,
                cantidadPasos);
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
            return Double.parseDouble(e.getTextContent().trim());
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
