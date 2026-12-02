package com.running.ui;

import com.francos.ui.EstadoVacio;
import com.running.model.PlanGenerado;
import com.running.service.calculo.CalendarioAnual;
import com.running.service.datos.CicloRepo;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.SwingConstants;

/** Pestaña Macrociclo: el año mes por mes con los ciclos y las carreras, y la carga de cada semana. */
final class MacrocicloPanel extends JPanel implements Recargable {

    private static final String[] MESES = {"Ene", "Feb", "Mar", "Abr", "May", "Jun", "Jul", "Ago", "Sep", "Oct", "Nov",
            "Dic"};
    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("dd/MM");

    private final CicloRepo ciclos;
    private final Consumer<String> estado;
    private final JComboBox<Integer> comboAnio = new JComboBox<>();
    private final JLabel mensaje = new JLabel(" ");
    private final List<Object[]> filas = new ArrayList<>();
    private final TablaEditable tabla;
    private final JPanel zonaGrafico = new JPanel(new BorderLayout());

    private Map<Long, PlanGenerado> planes = Map.of();
    private boolean actualizando;

    MacrocicloPanel(CicloRepo ciclos, Consumer<String> estado, Runnable irAPlan) {
        super(new CardLayout());
        this.ciclos = ciclos;
        this.estado = estado;
        JPanel datos = new JPanel(new BorderLayout(0, 8));
        datos.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        add(datos, "datos");
        add(new EstadoVacio("Todavía no hay ciclos",
                "El macrociclo muestra tus ciclos del año mes a mes, con su fase, su carrera y el volumen de cada "
                        + "semana. Aparece cuando generes el primero.", "Generar un plan", irAPlan), "vacio");

        String[] columnas = new String[13];
        columnas[0] = "Ciclo";
        System.arraycopy(MESES, 0, columnas, 1, 12);
        tabla = TablaDatos.crear(columnas, filas);
        tabla.setRowHeight(44); // cada celda lleva dos líneas (fase y carrera) en Inter
        tabla.getColumnModel().getColumn(0).setPreferredWidth(190);
        for (int i = 1; i <= 12; i++) tabla.getColumnModel().getColumn(i).setPreferredWidth(72);

        JPanel arriba = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        arriba.add(new JLabel("Año:"));
        arriba.add(comboAnio);
        mensaje.setForeground(Estilo.gris());
        arriba.add(mensaje);
        comboAnio.addActionListener(e -> {
            if (!actualizando) mostrarAnio();
        });

        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(Estilo.bordeFino());
        sp.setPreferredSize(new java.awt.Dimension(600, 130));
        zonaGrafico.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, sp, zonaGrafico);
        split.setResizeWeight(0.3);
        split.setBorder(null);
        datos.add(arriba, BorderLayout.NORTH);
        datos.add(split, BorderLayout.CENTER);
        recargar();
    }

    @Override
    public void recargar() {
        try {
            Map<Long, PlanGenerado> leidos = new TreeMap<>();
            for (CicloRepo.Resumen r : ciclos.listar()) ciclos.cargar(r.id()).ifPresent(p -> leidos.put(r.id(), p));
            planes = leidos;
        } catch (SQLException | RuntimeException e) {
            planes = Map.of();
            mensaje.setText("No se pudieron leer los ciclos: " + e.getMessage());
            comboAnio.removeAllItems();
            filas.clear();
            tabla.refrescar();
            zonaGrafico.removeAll();
            zonaGrafico.revalidate();
            zonaGrafico.repaint();
            return;
        }
        Integer elegido = (Integer) comboAnio.getSelectedItem();
        List<Integer> anios = new ArrayList<>(new TreeSet<>(CalendarioAnual.anios(planes)));
        actualizando = true;
        try {
            comboAnio.removeAllItems();
            anios.forEach(comboAnio::addItem);
            if (elegido != null && anios.contains(elegido)) comboAnio.setSelectedItem(elegido);
            else if (anios.contains(LocalDate.now().getYear())) comboAnio.setSelectedItem(LocalDate.now().getYear());
            else if (!anios.isEmpty()) comboAnio.setSelectedIndex(anios.size() - 1);
        } finally {
            actualizando = false;
        }
        mostrarAnio();
    }

    /** Texto de una celda en varias líneas; las vacías quedan vacías. */
    private static String html(String texto) {
        return texto.isEmpty() ? "" : "<html>" + texto + "</html>";
    }

    private void mostrarAnio() {
        filas.clear();
        zonaGrafico.removeAll();
        Integer anio = (Integer) comboAnio.getSelectedItem();
        ((CardLayout) getLayout()).show(this, anio == null && planes.isEmpty() ? "vacio" : "datos");
        if (anio == null) {
            mensaje.setText(planes.isEmpty() ? " " : "Ningún ciclo tiene semanas con fecha.");
            tabla.refrescar();
            zonaGrafico.revalidate();
            zonaGrafico.repaint();
            return;
        }
        mensaje.setText(" ");
        for (CalendarioAnual.Fila f : CalendarioAnual.calendario(anio, planes)) {
            Object[] fila = new Object[13];
            fila[0] = html(f.nombre().replace(" · carrera", "<br>carrera"));
            for (int m = 0; m < 12; m++) fila[m + 1] = html(f.meses().get(m).replace(" · ", "<br>"));
            filas.add(fila);
        }
        tabla.refrescar();

        List<CalendarioAnual.PuntoCarga> carga = CalendarioAnual.carga(anio, planes);
        if (carga.isEmpty()) {
            zonaGrafico.add(new JLabel("Ninguna semana de un ciclo empieza en " + anio + ".", SwingConstants.CENTER),
                    BorderLayout.CENTER);
        } else {
            List<LocalDate> lunes = new ArrayList<>(new TreeSet<>(carga.stream().map(CalendarioAnual.PuntoCarga::lunes).toList()));
            List<String> categorias = lunes.stream().map(d -> d.format(DIA_MES)).toList();
            Map<String, double[]> series = new LinkedHashMap<>();
            for (CalendarioAnual.PuntoCarga p : carga) {
                double[] valores = series.computeIfAbsent("Ciclo " + p.cicloId(), k -> {
                    double[] v = new double[lunes.size()];
                    java.util.Arrays.fill(v, Double.NaN);
                    return v;
                });
                valores[lunes.indexOf(p.lunes())] = Math.round(p.planillaKm() * 10) / 10.0;
            }
            zonaGrafico.add(Graficos.barras("Volumen por semana, según la planilla (lunes de cada semana)", "km",
                    categorias, series), BorderLayout.CENTER);
        }
        zonaGrafico.revalidate();
        zonaGrafico.repaint();
        estado.accept("Macrociclo " + anio + ": " + filas.size() + (filas.size() == 1 ? " ciclo." : " ciclos."));
    }
}
