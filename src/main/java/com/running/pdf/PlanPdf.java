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
import com.running.model.PerfilVelocidad;
import com.running.model.RangoRitmo;
import com.running.model.RitmosMcMillan;
import com.running.service.calculo.RolDia;
import com.running.service.ritmos.LectorMcMillan;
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
     * @param zonasFc las zonas de FC del corredor, solo como dato (vacía sin FCU: no se muestran)
     * @throws IllegalArgumentException si no se puede escribir el archivo
     */
    public static void exportar(PlanGenerado plan, RitmosMcMillan ritmos, PerfilVelocidad perfil, List<Zona> zonasFc,
                                Path destino) {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 36, 36, 40, 40);
        try {
            PdfWriter.getInstance(doc, salida);
            doc.open();
            cabecera(doc, plan, ritmos);
            doc.add(new Paragraph("Ritmos de entrenamiento (McMillan, " + LectorMcMillan.nombre(perfil) + ")", SECCION));
            doc.add(tablaRitmos(ritmos, perfil));
            if (!zonasFc.isEmpty()) {
                doc.add(new Paragraph("Zonas de frecuencia cardíaca (solo como dato)", SECCION));
                doc.add(tablaZonas(zonasFc));
            }
            doc.add(new Paragraph("Los días se hacen en orden, cuando puedas dentro de la semana. Dejá al menos un día "
                    + "entre la calidad y la larga.", GRIS));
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

    private static void cabecera(Document doc, PlanGenerado plan, RitmosMcMillan ritmos) throws DocumentException {
        Parametros p = plan.parametros();
        doc.add(new Paragraph("Plan de entrenamiento · " + Textos.nombre(p.distancia()), TITULO));
        String bloques = String.join(" + ", p.bloques().stream()
                .map(b -> Textos.nombre(b.fase()) + " " + b.semanas()).toList());
        Paragraph datos = new Paragraph("Carrera: " + EntradaPlan.formatearFecha(p.carrera()) + "  ·  Nivel " + p.nivel()
                + "  ·  " + p.dias() + " días por semana  ·  Bloques: " + bloques + "  ·  desde el "
                + EntradaPlan.formatearFecha(p.inicio())
                + (ritmos.origen() != null ? "  ·  Marca: " + ritmos.origen() : ""), SUBTITULO);
        datos.setSpacingAfter(8);
        doc.add(datos);
        if (!plan.avisos().isEmpty()) {
            doc.add(new Paragraph("Avisos", SECCION));
            for (String aviso : plan.avisos()) doc.add(new Paragraph("- " + limpiar(aviso), TEXTO));
            doc.add(new Paragraph(" ", TEXTO));
        }
    }

    private static PdfPTable tablaRitmos(RitmosMcMillan r, PerfilVelocidad perfil) throws DocumentException {
        PdfPTable t = new PdfPTable(new float[]{1, 4, 3});
        t.setWidthPercentage(70);
        t.setHorizontalAlignment(Element.ALIGN_LEFT);
        t.setSpacingBefore(4);
        t.setSpacingAfter(10);
        for (String h : new String[]{"Zona", "Ritmo", "min/km"}) t.addCell(cabeceraCelda(h));
        Object[][] filas = {
                {"Z1", "Recovery (recuperación, pausas)", r.entrenamiento().get(RitmosMcMillan.RECOVERY)},
                {"Z2", "Easy (rodajes)", r.entrenamiento().get(RitmosMcMillan.EASY)},
                {"Z2", "Long (tirada larga)", r.entrenamiento().get(RitmosMcMillan.LONG)},
                {"Z3", "Tempo", r.entrenamiento().get(RitmosMcMillan.TEMPO)},
                {"Z3", "Cruise (intervalos de crucero)", r.entrenamiento().get(RitmosMcMillan.CRUISE)},
                {"Z4", "Speed 1000-1200 m", union(r, perfil, 1000, 1200)},
                {"Z5", "Speed 400 m", r.speed().get(perfil).get(400)},
        };
        for (Object[] f : filas) {
            t.addCell(celda((String) f[0], TEXTO, Element.ALIGN_LEFT));
            t.addCell(celda((String) f[1], TEXTO, Element.ALIGN_LEFT));
            t.addCell(celda(f[2] == null ? "-" : EntradaCorredor.formatearRango((RangoRitmo) f[2]), TEXTO, Element.ALIGN_LEFT));
        }
        return t;
    }

    private static RangoRitmo union(RitmosMcMillan r, PerfilVelocidad perfil, int a, int b) {
        RangoRitmo x = r.speed().get(perfil).get(a);
        RangoRitmo y = r.speed().get(perfil).get(b);
        return new RangoRitmo(Math.min(x.minSegKm(), y.minSegKm()), Math.max(x.maxSegKm(), y.maxSegKm()));
    }

    private static PdfPTable tablaZonas(List<Zona> zonas) throws DocumentException {
        PdfPTable t = new PdfPTable(new float[]{1, 4, 3});
        t.setWidthPercentage(70);
        t.setHorizontalAlignment(Element.ALIGN_LEFT);
        t.setSpacingBefore(4);
        t.setSpacingAfter(10);
        for (String h : new String[]{"Zona", "Nombre", "FC (lpm)"}) t.addCell(cabeceraCelda(h));
        for (Zona z : zonas) {
            t.addCell(celda("Z" + z.numero(), TEXTO, Element.ALIGN_LEFT));
            t.addCell(celda(z.nombre(), TEXTO, Element.ALIGN_LEFT));
            t.addCell(celda(z.fcMax() == null ? z.fcMin() + "+" : z.fcMin() + "-" + z.fcMax(), TEXTO, Element.ALIGN_LEFT));
        }
        return t;
    }

    /** El título de la semana va dentro de la tabla, así nunca queda solo al final de una página. */
    private static PdfPCell tituloSemana(SemanaPlan s) {
        String titulo = "Semana " + s.semana().numero() + " · " + Textos.nombre(s.semana().fase())
                + (s.semana().semanaCarrera() ? " (carrera)" : "") + " · lunes "
                + EntradaPlan.formatearFecha(s.semana().lunes());
        String carga = "Teoría " + Textos.km(s.teoriaKm()) + "  ·  Planilla " + Textos.km(s.planillaKm())
                + "  ·  Suave estimado " + Textos.porcentaje(s.balanceBaja());
        Paragraph p = new Paragraph();
        p.add(new Phrase(titulo, SECCION));
        p.add(new Phrase("   " + carga, GRIS));
        PdfPCell c = new PdfPCell(p);
        c.setColspan(5);
        c.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
        c.setPaddingTop(10);
        c.setPaddingBottom(3);
        c.setPaddingLeft(0);
        return c;
    }

    private static PdfPTable tablaSemana(SemanaPlan s) throws DocumentException {
        PdfPTable t = new PdfPTable(new float[]{2.2f, 3.2f, 8f, 1.3f, 1.1f});
        t.setWidthPercentage(100);
        t.setKeepTogether(true);
        t.addCell(tituloSemana(s));
        for (String h : new String[]{"Día", "Salida", "Estructura", "km", "Min"}) t.addCell(cabeceraCelda(h));
        for (SesionGenerada x : s.sesiones()) {
            if (x.salida().tipo() == TipoSalida.CARRERA) {
                t.addCell(celda(Textos.dia(x.dia()), NEGRITA, Element.ALIGN_LEFT));
                t.addCell(celda("Carrera", NEGRITA, Element.ALIGN_LEFT));
                t.addCell(celda("", NEGRITA, Element.ALIGN_LEFT));
                t.addCell(celda(String.format(java.util.Locale.ROOT, "%.1f", x.salida().km()).replace('.', ','), NEGRITA,
                        Element.ALIGN_RIGHT));
                t.addCell(celda("", NEGRITA, Element.ALIGN_RIGHT));
                continue;
            }
            String estructura = Textos.estructura(x.salida());
            if (x.dia().rol() == RolDia.PREVIA_CARRERA) estructura += " · con 4-6 aceleraciones cortas";
            t.addCell(celda(Textos.dia(x.dia()), TEXTO, Element.ALIGN_LEFT));
            t.addCell(celda(Textos.nombre(x.salida().tipo()) + " " + x.salida().nivel(), TEXTO, Element.ALIGN_LEFT));
            t.addCell(celda(estructura, TEXTO, Element.ALIGN_LEFT));
            t.addCell(celda(String.format(java.util.Locale.ROOT, "%.1f", x.salida().km()).replace('.', ','), TEXTO,
                    Element.ALIGN_RIGHT));
            t.addCell(celda(String.valueOf(Math.round(x.salida().minutos())), TEXTO, Element.ALIGN_RIGHT));
        }
        if (s.semana().semanaCarrera()) {
            PdfPCell nota = celda("El día anterior a la carrera: 20 min suaves o nada.", GRIS, Element.ALIGN_LEFT);
            nota.setColspan(5);
            t.addCell(nota);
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
