package com.running.ui;

import com.francos.ui.TemaFrancOS;
import com.running.service.analisis.Marca;
import com.running.service.calculo.EntradaCorredor;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.text.FieldPosition;
import java.text.NumberFormat;
import java.text.ParsePosition;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.Map;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.Axis;
import org.jfree.chart.axis.CategoryLabelPositions;
import org.jfree.chart.axis.DateAxis;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.renderer.category.BarRenderer;
import org.jfree.chart.renderer.category.LineAndShapeRenderer;
import org.jfree.chart.renderer.category.StandardBarPainter;
import org.jfree.chart.renderer.xy.XYLineAndShapeRenderer;
import org.jfree.data.category.DefaultCategoryDataset;
import org.jfree.data.time.Day;
import org.jfree.data.time.TimeSeries;
import org.jfree.data.time.TimeSeriesCollection;

/**
 * Gráficos de JFreeChart con el tema de FrancOS, en claro u oscuro: fondo del contenido, líneas finas, la última
 * serie (lo hecho) en verde y las anteriores en grises.
 */
final class Graficos {

    private Graficos() {}

    /** Color de la serie {@code i} de {@code n}: la última en verde, las otras en grises que se alternan. */
    static Color serie(int i, int n) {
        if (i == n - 1) return Estilo.acento();
        Color g = Estilo.gris();
        Color f = Estilo.contenido();
        return i % 2 == 0 ? g : new Color((g.getRed() + f.getRed()) / 2, (g.getGreen() + f.getGreen()) / 2,
                (g.getBlue() + f.getBlue()) / 2);
    }

    /** Barras agrupadas: una serie por entrada de {@code series}, con un valor por categoría. */
    static ChartPanel barras(String titulo, String ejeY, List<String> categorias, Map<String, double[]> series) {
        JFreeChart chart = ChartFactory.createBarChart(titulo, "", ejeY, datos(categorias, series),
                PlotOrientation.VERTICAL, series.size() > 1, true, false);
        CategoryPlot plot = chart.getCategoryPlot();
        BarRenderer r = (BarRenderer) plot.getRenderer();
        r.setBarPainter(new StandardBarPainter());
        r.setShadowVisible(false);
        r.setItemMargin(0.05);
        // Las barras parten de cero; con todo en cero el eje no se achica a 1E-9
        double max = series.values().stream().flatMapToDouble(java.util.Arrays::stream).filter(v -> !Double.isNaN(v))
                .max().orElse(0);
        ((NumberAxis) plot.getRangeAxis()).setRange(0, max <= 0 ? 10 : max * 1.1);
        estilo(chart, plot, categorias.size() > 12);
        return panel(chart);
    }

    /** Líneas con puntos; un valor NaN deja un hueco. */
    static ChartPanel lineas(String titulo, String ejeY, List<String> categorias, Map<String, double[]> series,
                             double min, double max) {
        JFreeChart chart = ChartFactory.createLineChart(titulo, "", ejeY, datos(categorias, series),
                PlotOrientation.VERTICAL, true, true, false);
        CategoryPlot plot = chart.getCategoryPlot();
        LineAndShapeRenderer r = (LineAndShapeRenderer) plot.getRenderer();
        r.setDefaultShapesVisible(true);
        for (int i = 0; i < series.size(); i++) r.setSeriesStroke(i, new BasicStroke(1.6f));
        ((NumberAxis) plot.getRangeAxis()).setRange(min, max);
        estilo(chart, plot, categorias.size() > 12);
        return panel(chart);
    }

    /** Evolución de las marcas: una línea por distancia, con el ritmo en min/km (más abajo es más lento). */
    static ChartPanel marcas(String titulo, Map<String, List<Marca>> series) {
        TimeSeriesCollection ds = new TimeSeriesCollection();
        for (Map.Entry<String, List<Marca>> en : series.entrySet()) {
            TimeSeries ts = new TimeSeries(en.getKey());
            for (Marca m : en.getValue()) {
                ts.addOrUpdate(new Day(Date.from(LocalDate.parse(m.fecha()).atStartOfDay(ZoneId.systemDefault()).toInstant())),
                        m.ritmoSegKm());
            }
            ds.addSeries(ts);
        }
        JFreeChart chart = ChartFactory.createTimeSeriesChart(titulo, "", "Ritmo (min/km)", ds, true, true, false);
        XYPlot plot = chart.getXYPlot();
        NumberAxis y = (NumberAxis) plot.getRangeAxis();
        y.setAutoRangeIncludesZero(false);
        y.setInverted(true); // mejorar es ir hacia arriba
        y.setNumberFormatOverride(new NumberFormat() {
            @Override
            public StringBuffer format(double v, StringBuffer sb, FieldPosition p) {
                return sb.append(EntradaCorredor.formatearRitmo((int) Math.round(v)));
            }

            @Override
            public StringBuffer format(long v, StringBuffer sb, FieldPosition p) {
                return format((double) v, sb, p);
            }

            @Override
            public Number parse(String s, ParsePosition p) {
                return null;
            }
        });
        ((DateAxis) plot.getDomainAxis()).setDateFormatOverride(new java.text.SimpleDateFormat("dd/MM/yy"));
        XYLineAndShapeRenderer r = (XYLineAndShapeRenderer) plot.getRenderer();
        r.setDefaultShapesVisible(true);
        for (int i = 0; i < series.size(); i++) {
            r.setSeriesPaint(i, serie(i, series.size()));
            r.setSeriesStroke(i, new BasicStroke(2f));
        }
        plot.setBackgroundPaint(Estilo.contenido());
        plot.setDomainGridlinePaint(Estilo.linea());
        plot.setRangeGridlinePaint(Estilo.linea());
        plot.setOutlineVisible(false);
        ejes(plot.getDomainAxis(), plot.getRangeAxis());
        base(chart);
        return panel(chart);
    }

    private static DefaultCategoryDataset datos(List<String> categorias, Map<String, double[]> series) {
        DefaultCategoryDataset ds = new DefaultCategoryDataset();
        for (Map.Entry<String, double[]> en : series.entrySet()) {
            for (int i = 0; i < categorias.size(); i++) {
                double v = en.getValue()[i];
                ds.addValue(Double.isNaN(v) ? null : (Number) v, en.getKey(), categorias.get(i));
            }
        }
        return ds;
    }

    private static void estilo(JFreeChart chart, CategoryPlot plot, boolean etiquetasInclinadas) {
        plot.setBackgroundPaint(Estilo.contenido());
        plot.setRangeGridlinePaint(Estilo.linea());
        plot.setOutlineVisible(false);
        int n = plot.getDataset().getRowCount();
        for (int i = 0; i < n; i++) plot.getRenderer().setSeriesPaint(i, serie(i, n));
        ejes(plot.getDomainAxis(), plot.getRangeAxis());
        if (etiquetasInclinadas) plot.getDomainAxis().setCategoryLabelPositions(CategoryLabelPositions.UP_45);
        base(chart);
    }

    /** Rótulos y marcas de los ejes en los colores del tema (los de JFreeChart no se leen en oscuro). */
    private static void ejes(Axis... ejes) {
        for (Axis a : ejes) {
            a.setLabelPaint(Estilo.gris());
            a.setLabelFont(TemaFrancOS.letra(11f, Font.PLAIN));
            a.setTickLabelPaint(Estilo.gris());
            a.setTickLabelFont(TemaFrancOS.letra(11f, Font.PLAIN));
            a.setAxisLinePaint(Estilo.linea());
            a.setTickMarkPaint(Estilo.linea());
        }
    }

    private static void base(JFreeChart chart) {
        chart.setBackgroundPaint(Estilo.contenido());
        chart.getTitle().setFont(TemaFrancOS.letra(12.5f, Font.BOLD));
        chart.getTitle().setPaint(Estilo.texto());
        if (chart.getLegend() != null) {
            chart.getLegend().setBackgroundPaint(Estilo.contenido());
            chart.getLegend().setItemPaint(Estilo.texto());
            chart.getLegend().setItemFont(TemaFrancOS.letra(11f, Font.PLAIN));
            chart.getLegend().setFrame(org.jfree.chart.block.BlockBorder.NONE);
        }
    }

    private static ChartPanel panel(JFreeChart chart) {
        ChartPanel cp = new ChartPanel(chart);
        cp.setPreferredSize(new Dimension(520, 280));
        cp.setBorder(Estilo.bordeFino());
        return cp;
    }
}
