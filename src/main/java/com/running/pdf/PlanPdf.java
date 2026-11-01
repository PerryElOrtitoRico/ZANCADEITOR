package com.running.pdf;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.running.model.Parametros;
import com.running.model.PlanGenerado;
import com.running.model.SemanaPlan;
import com.running.model.SesionGenerada;
import com.running.model.TipoSalida;
import com.running.model.Zona;
import com.running.service.calculo.EntradaCorredor;
import com.running.service.calculo.EntradaPlan;
import com.running.service.calculo.Textos;
import com.running.service.datos.IntercambioArchivos;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Exporta el plan a un PDF para imprimir: cabecera, zonas y una fila por día de cada semana. */
public final class PlanPdf {

    private static final Font TITULO = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16);
    private static final Font SUBTITULO = FontFactory.getFont(FontFactory.HELVETICA, 10, new Color(0x6e, 0x6e, 0x6e));
    private static final Font SECCION = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11);
    private static final Font TEXTO = FontFactory.getFont(FontFactory.HELVETICA, 9);
    private static final Font NEGRITA = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9);
    private static final Font GRIS = FontFactory.getFont(FontFactory.HELVETICA, 9, new Color(0x6e, 0x6e, 0x6e));
    private static final Color CABECERA = new Color(0xe9, 0xe9, 0xe9);
    private static final Color BORDE = new Color(0xc4, 0xc4, 0xc4);

    private PlanPdf() {}

    /**
     * @throws IllegalArgumentException si no se puede escribir el archivo
     */
    public static void exportar(PlanGenerado plan, List<Zona> zonas, Path destino) {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 36, 36, 40, 40);
        try {
            PdfWriter.getInstance(doc, salida);
            doc.open();
            cabecera(doc, plan);
            doc.add(new Paragraph("Zonas de frecuencia cardíaca", SECCION));
            doc.add(tablaZonas(zonas));
            for (SemanaPlan semana : plan.semanas()) {
                doc.add(tablaSemana(semana));
            }
        } catch (DocumentException e) {
            throw new IllegalArgumentException("No se pudo armar el PDF: " + e.getMessage(), e);
        } finally {
            doc.close();
        }
        IntercambioArchivos.guardar(destino, salida.toByteArray());
    }

    private static void cabecera(Document doc, PlanGenerado plan) throws DocumentException {
        Parametros p = plan.parametros();
        doc.add(new Paragraph("Plan de entrenamiento · " + Textos.nombre(p.distancia()), TITULO));
        Paragraph datos = new Paragraph("Carrera: " + EntradaPlan.formatearFecha(p.carrera()) + "  ·  Nivel " + p.nivel()
                + "  ·  " + p.dias() + " días por semana  ·  FCU " + p.fcu() + " lpm  ·  "
                + plan.semanas().size() + " semanas  ·  generado el " + EntradaPlan.formatearFecha(p.hoy()), SUBTITULO);
        datos.setSpacingAfter(8);
        doc.add(datos);
        if (!plan.avisos().isEmpty()) {
            doc.add(new Paragraph("Avisos", SECCION));
            for (String aviso : plan.avisos()) doc.add(new Paragraph("- " + limpiar(aviso), TEXTO));
            doc.add(new Paragraph(" ", TEXTO));
        }
    }

    private static PdfPTable tablaZonas(List<Zona> zonas) throws DocumentException {
        PdfPTable t = new PdfPTable(new float[]{1, 4, 3, 3});
        t.setWidthPercentage(100);
        t.setSpacingBefore(4);
        t.setSpacingAfter(10);
        for (String h : new String[]{"Zona", "Nombre", "FC (lpm)", "Ritmo (min/km)"}) t.addCell(cabeceraCelda(h));
        for (Zona z : zonas) {
            t.addCell(celda("Z" + z.numero(), TEXTO, Element.ALIGN_LEFT));
            t.addCell(celda(z.nombre(), TEXTO, Element.ALIGN_LEFT));
            t.addCell(celda(z.fcMax() == null ? z.fcMin() + "+" : z.fcMin() + "-" + z.fcMax(), TEXTO, Element.ALIGN_LEFT));
            t.addCell(celda(z.ritmoSegKm() == null ? "-" : EntradaCorredor.formatearRitmo(z.ritmoSegKm()), TEXTO,
                    Element.ALIGN_LEFT));
        }
        return t;
    }

    /** El título de la semana va dentro de la tabla, así nunca queda solo al final de una página. */
    private static PdfPCell tituloSemana(SemanaPlan s) {
        String titulo = "Semana " + s.semana().numero() + " · " + Textos.nombre(s.semana().fase())
                + (s.semana().recuperacion() ? " (recuperación)" : "") + " · lunes "
                + EntradaPlan.formatearFecha(s.semana().lunes());
        String carga = "Teoría " + Textos.duracion(s.teoria()) + "  ·  Planilla " + Textos.duracion(s.planilla())
                + "  ·  Baja intensidad estimada " + Textos.porcentaje(s.balanceBaja());
        Paragraph p = new Paragraph();
        p.add(new Phrase(titulo, SECCION));
        p.add(new Phrase("   " + carga, GRIS));
        PdfPCell c = new PdfPCell(p);
        c.setColspan(4);
        c.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
        c.setPaddingTop(10);
        c.setPaddingBottom(3);
        c.setPaddingLeft(0);
        return c;
    }

    private static PdfPTable tablaSemana(SemanaPlan s) throws DocumentException {
        PdfPTable t = new PdfPTable(new float[]{2.2f, 3f, 7f, 1.4f});
        t.setWidthPercentage(100);
        t.setKeepTogether(true);
        t.addCell(tituloSemana(s));
        for (String h : new String[]{"Día", "Salida", "Estructura", "Min"}) t.addCell(cabeceraCelda(h));
        Map<LocalDate, SesionGenerada> porDia = new HashMap<>();
        s.sesiones().forEach(x -> porDia.put(x.dia().fecha(), x));
        for (int i = 0; i < 7; i++) {
            LocalDate fecha = s.semana().lunes().plusDays(i);
            String dia = Textos.nombre(fecha.getDayOfWeek()) + " " + fecha.getDayOfMonth() + "/" + fecha.getMonthValue();
            SesionGenerada x = porDia.get(fecha);
            if (x == null) {
                t.addCell(celda(dia, GRIS, Element.ALIGN_LEFT));
                t.addCell(celda("Descanso", GRIS, Element.ALIGN_LEFT));
                t.addCell(celda("", GRIS, Element.ALIGN_LEFT));
                t.addCell(celda("", GRIS, Element.ALIGN_RIGHT));
            } else if (x.salida().tipo() == TipoSalida.CARRERA) {
                t.addCell(celda(dia, NEGRITA, Element.ALIGN_LEFT));
                t.addCell(celda("Carrera", NEGRITA, Element.ALIGN_LEFT));
                t.addCell(celda("", NEGRITA, Element.ALIGN_LEFT));
                t.addCell(celda("", NEGRITA, Element.ALIGN_RIGHT));
            } else {
                t.addCell(celda(dia, TEXTO, Element.ALIGN_LEFT));
                t.addCell(celda(Textos.nombre(x.salida().tipo()) + " (nivel " + x.salida().nivel() + ")", TEXTO,
                        Element.ALIGN_LEFT));
                t.addCell(celda(Textos.estructura(x.salida().bloques()), TEXTO, Element.ALIGN_LEFT));
                t.addCell(celda(String.valueOf(Math.round(x.salida().minutos())), TEXTO, Element.ALIGN_RIGHT));
            }
        }
        return t;
    }

    private static PdfPCell cabeceraCelda(String texto) {
        PdfPCell c = celda(texto, NEGRITA, Element.ALIGN_LEFT);
        c.setBackgroundColor(CABECERA);
        return c;
    }

    private static PdfPCell celda(String texto, Font fuente, int alineacion) {
        PdfPCell c = new PdfPCell(new Phrase(limpiar(texto), fuente));
        c.setHorizontalAlignment(alineacion);
        c.setPadding(3);
        c.setBorderColor(BORDE);
        c.setBorderWidth(0.5f);
        return c;
    }

    /** La fuente estándar del PDF no tiene el subíndice de VO₂: se escribe con un 2 común. */
    private static String limpiar(String texto) {
        return texto.replace('₂', '2');
    }
}
