package com.running.ui;

import com.francos.ui.MarcaEstado;
import com.francos.ui.TemaFrancOS;
import com.running.model.SemanaPlan;
import com.running.registro.AnotacionSesion;
import com.running.registro.EscalaFinal;
import com.running.registro.EscalaLlegada;
import com.running.model.SesionGenerada;
import com.running.model.TipoSalida;
import com.running.service.calculo.RolDia;
import com.running.service.analisis.ProgresoCiclo;
import com.running.service.calculo.EntradaPlan;
import com.running.service.calculo.Textos;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;

/** La grilla de una semana: un día por fila, con la salida planeada y lo hecho. Editar una salida abre el editor. */
final class SemanaTabla extends JPanel {

    private final JLabel titulo = new JLabel(" ");
    private final JLabel balance = new JLabel(" ");
    private final JButton editar = new JButton("Editar salida…");
    private final JButton verDetalle = new JButton("Ver lo hecho…");
    private final TablaEditable tabla;
    private final Consumer<SesionGenerada> alEditar;

    /** Un día del plan: la salida y lo hecho (null si no hay nada). */
    private record Fila(SesionGenerada sesion, ProgresoCiclo.Hecho hecho, AnotacionSesion anotacion) {}

    private final List<Fila> filas = new ArrayList<>();

    SemanaTabla(Consumer<SesionGenerada> alEditar) {
        super(new BorderLayout(0, 6));
        this.alEditar = alEditar;
        tabla = new TablaEditable(new String[]{"Día", "Salida planificada", "Estructura con ritmos", "km", "Hecho (km)",
                "Cómo empecé", "Cómo terminé"}, new TablaEditable.Celdas() {
            @Override
            public int filas() {
                return filas.size();
            }

            @Override
            public Object leer(int f, int c) {
                return celda(filas.get(f), c);
            }

            @Override
            public boolean editable(int f, int c) {
                return false;
            }

            @Override
            public String escribir(int f, int c, String valor) {
                return null;
            }
        }, () -> { });
        tabla.getColumnModel().getColumn(0).setPreferredWidth(110);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(190);
        tabla.getColumnModel().getColumn(2).setPreferredWidth(420);
        tabla.getColumnModel().getColumn(3).setPreferredWidth(50);
        tabla.getColumnModel().getColumn(4).setPreferredWidth(90);
        tabla.getColumnModel().getColumn(5).setPreferredWidth(230);
        tabla.getColumnModel().getColumn(6).setPreferredWidth(100);
        // Estado por forma: ✓ si ya hay algo hecho ese día, ○ si falta (los días no tienen fecha fija: no hay salteados)
        tabla.getColumnModel().getColumn(0).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foco, int f, int c) {
                super.getTableCellRendererComponent(t, v, sel, foco, f, c);
                boolean hecho = f < filas.size() && filas.get(f).hecho() != null;
                setIcon(MarcaEstado.icono(hecho ? MarcaEstado.Estado.HECHO : MarcaEstado.Estado.PENDIENTE));
                getAccessibleContext().setAccessibleDescription(hecho ? "hecho" : "pendiente");
                return this;
            }
        });
        tabla.getSelectionModel().addListSelectionListener(e -> actualizarBoton());
        tabla.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) editarElegida();
            }
        });
        editar.setEnabled(false);
        editar.addActionListener(e -> editarElegida());
        verDetalle.setEnabled(false);
        verDetalle.addActionListener(e -> mostrarDetalle());

        titulo.setFont(TemaFrancOS.letra(14f, java.awt.Font.BOLD));
        JPanel arriba = new JPanel(new BorderLayout());
        arriba.add(titulo, BorderLayout.WEST);
        balance.setForeground(Estilo.gris());
        arriba.add(balance, BorderLayout.EAST);
        add(arriba, BorderLayout.NORTH);
        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(Estilo.bordeFino());
        sp.setPreferredSize(new java.awt.Dimension(600, 8 * 24 + 8));
        add(sp, BorderLayout.CENTER);
        JPanel abajo = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        abajo.add(editar);
        abajo.add(javax.swing.Box.createHorizontalStrut(6));
        abajo.add(verDetalle);
        JLabel nota = new JLabel("   Cambia el tipo y el nivel de la salida; la planilla y el balance de la semana se recalculan.");
        nota.setForeground(Estilo.gris());
        abajo.add(nota);
        add(abajo, BorderLayout.SOUTH);
        setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
    }

    void vaciar() {
        filas.clear();
        titulo.setText(" ");
        balance.setText(" ");
        tabla.refrescar();
        actualizarBoton();
    }

    /**
     * {@code hechoPorSesion} puede ser null si no se pudo analizar lo hecho; {@code anotaciones} (por id de la sesión)
     * trae cómo empecé y cómo terminé.
     */
    void mostrar(SemanaPlan semana, Map<String, ProgresoCiclo.Hecho> hechoPorSesion,
                 Map<String, AnotacionSesion> anotaciones) {
        filas.clear();
        for (SesionGenerada s : semana.sesiones()) {
            filas.add(new Fila(s, hechoPorSesion == null ? null : hechoPorSesion.get(s.id()),
                    anotaciones == null ? null : anotaciones.get(s.id())));
        }
        titulo.setText("Semana " + semana.semana().numero() + " · " + Textos.nombre(semana.semana().fase())
                + " · lunes "
                + EntradaPlan.formatearFecha(semana.semana().lunes()));
        balance.setText("<html>Planilla " + Textos.km(semana.planillaKm()) + " · suave estimado "
                + Textos.porcentaje(semana.balanceBaja()) + "<br>Los días se hacen en orden, cuando puedas. Dejá al menos"
                + " un día entre la calidad y la larga."
                + "</html>");
        tabla.refrescar();
        actualizarBoton();
    }

    private static Object celda(Fila f, int col) {
        SesionGenerada s = f.sesion();
        return switch (col) {
            case 0 -> Textos.dia(s.dia());
            case 1 -> s.salida().tipo() == TipoSalida.CARRERA ? "Carrera"
                    : Textos.nombre(s.salida().tipo()) + " " + s.salida().nivel();
            case 2 -> s.salida().tipo() == TipoSalida.CARRERA ? ""
                    : Textos.estructura(s.salida()) + (s.dia().rol() == RolDia.PREVIA_CARRERA ? " · con 4-6 aceleraciones" : "");
            case 3 -> Textos.km(s.salida().km()) + (s.salida().tipo() == TipoSalida.CARRERA ? ""
                    : " · " + Math.round(s.salida().minutos()) + "'");
            case 4 -> f.hecho() == null ? "" : Textos.km(f.hecho().km());
            case 5 -> f.anotacion() == null || f.anotacion().comoLlegue() == null ? "" : textoLlegada(f.anotacion().comoLlegue());
            default -> textoFinal(f);
        };
    }

    /** Cómo terminé: lo anotado en la sesión y, si no hay, lo que dice la salida; con el texto de la escala. */
    private static String textoFinal(Fila f) {
        Integer v = f.anotacion() != null && f.anotacion().comoTermine() != null ? f.anotacion().comoTermine()
                : f.hecho() == null ? null : f.hecho().comoTermine();
        if (v == null) return "";
        try {
            return EscalaFinal.deValor(v).texto();
        } catch (IllegalArgumentException e) {
            return String.valueOf(v);
        }
    }

    private static String textoLlegada(int v) {
        try {
            return EscalaLlegada.deValor(v).texto();
        } catch (IllegalArgumentException e) {
            return String.valueOf(v);
        }
    }

    private SesionGenerada elegida() {
        int fila = tabla.getSelectedRow();
        if (fila < 0 || fila >= filas.size()) return null;
        SesionGenerada s = filas.get(fila).sesion();
        return s.dia().rol() == RolDia.CARRERA ? null : s;
    }

    private void actualizarBoton() {
        editar.setEnabled(elegida() != null);
        verDetalle.setEnabled(detalleElegido() != null);
    }

    /** El detalle del TCX de lo hecho en la fila elegida; null si no hay. */
    private String detalleElegido() {
        int fila = tabla.getSelectedRow();
        if (fila < 0 || fila >= filas.size() || filas.get(fila).hecho() == null) return null;
        return filas.get(fila).hecho().detalle();
    }

    private void mostrarDetalle() {
        String detalle = detalleElegido();
        if (detalle == null) return;
        javax.swing.JTextArea texto = new javax.swing.JTextArea(detalle);
        texto.setEditable(false);
        texto.setFont(new java.awt.Font(java.awt.Font.MONOSPACED, java.awt.Font.PLAIN, texto.getFont().getSize()));
        javax.swing.JOptionPane.showMessageDialog(this, new JScrollPane(texto), "Lo hecho",
                javax.swing.JOptionPane.PLAIN_MESSAGE);
    }

    private void editarElegida() {
        SesionGenerada s = elegida();
        if (s != null) alEditar.accept(s);
    }
}
