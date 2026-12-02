package com.running.ui;

import com.running.model.PerfilVelocidad;
import com.running.model.RitmosMcMillan;
import com.running.model.SesionGenerada;
import com.running.model.TipoSalida;
import com.running.service.calculo.EditorPlan;
import com.running.service.calculo.Tablas;
import com.running.service.calculo.Textos;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;
import java.util.Optional;
import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

/** Diálogo para cambiar el tipo y el nivel de la salida de un día. */
final class EditorSalidaDialog extends JDialog {

    private final SesionGenerada original;
    private final Tablas tablas;
    private final RitmosMcMillan ritmos;
    private final PerfilVelocidad perfil;
    private final JComboBox<TipoSalida> tipo;
    private final JComboBox<Integer> nivel = new JComboBox<>();
    private final JLabel estructura = new JLabel(" ");
    private final JLabel minutos = new JLabel(" ");
    private SesionGenerada resultado;

    private EditorSalidaDialog(Component padre, SesionGenerada original, Tablas tablas, RitmosMcMillan ritmos, PerfilVelocidad perfil) {
        super(SwingUtilities.getWindowAncestor(padre), "Editar salida", ModalityType.APPLICATION_MODAL);
        this.original = original;
        this.tablas = tablas;
        this.ritmos = ritmos;
        this.perfil = perfil;
        tipo = new JComboBox<>(EditorPlan.tiposEditables(tablas).toArray(new TipoSalida[0]));
        tipo.setRenderer((lista, valor, i, sel, foco) -> {
            JLabel l = new JLabel(valor == null ? "" : Textos.nombre(valor));
            l.setOpaque(true);
            l.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
            l.setBackground(sel ? lista.getSelectionBackground() : lista.getBackground());
            l.setForeground(sel ? lista.getSelectionForeground() : lista.getForeground());
            return l;
        });

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(12, 12, 6, 12));
        fila(form, 0, "Día", new JLabel(Textos.nombre(original.dia().fecha().getDayOfWeek()) + " "
                + com.running.service.calculo.EntradaPlan.formatearFecha(original.dia().fecha())));
        fila(form, 1, "Tipo de salida", tipo);
        fila(form, 2, "Nivel", nivel);
        fila(form, 3, "Estructura", estructura);
        fila(form, 4, "Duración", minutos);

        tipo.setSelectedItem(original.salida().tipo());
        if (tipo.getSelectedItem() == null) tipo.setSelectedIndex(0);
        cargarNiveles(original.salida().nivel());
        tipo.addActionListener(e -> {
            cargarNiveles(-1);
            mostrar();
        });
        nivel.addActionListener(e -> mostrar());
        mostrar();

        JButton guardar = new JButton("Guardar");
        guardar.addActionListener(e -> {
            resultado = armar();
            dispose();
        });
        JButton cancelar = new JButton("Cancelar");
        cancelar.addActionListener(e -> dispose());
        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        botones.add(cancelar);
        botones.add(guardar);
        getRootPane().setDefaultButton(guardar);

        JLabel nota = new JLabel("La teoría de la semana no cambia; la planilla y el balance sí.");
        nota.setForeground(Estilo.gris());
        nota.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
        JPanel centro = new JPanel(new BorderLayout());
        centro.add(form, BorderLayout.CENTER);
        centro.add(nota, BorderLayout.SOUTH);
        add(centro, BorderLayout.CENTER);
        add(botones, BorderLayout.SOUTH);
        setMinimumSize(new java.awt.Dimension(460, 0));
        pack();
        setLocationRelativeTo(padre);
    }

    /** Muestra el diálogo; vacío si el usuario cancela. */
    static Optional<SesionGenerada> pedir(Component padre, SesionGenerada sesion, Tablas tablas, RitmosMcMillan ritmos, PerfilVelocidad perfil) {
        EditorSalidaDialog d = new EditorSalidaDialog(padre, sesion, tablas, ritmos, perfil);
        d.setVisible(true);
        return Optional.ofNullable(d.resultado);
    }

    private void cargarNiveles(int preferido) {
        List<Integer> niveles = EditorPlan.niveles((TipoSalida) tipo.getSelectedItem(), tablas);
        nivel.setModel(new DefaultComboBoxModel<>(niveles.toArray(new Integer[0])));
        if (niveles.contains(preferido)) nivel.setSelectedItem(preferido);
        else if (!niveles.isEmpty()) nivel.setSelectedIndex(0);
    }

    private SesionGenerada armar() {
        return EditorPlan.editar(original, (TipoSalida) tipo.getSelectedItem(), (Integer) nivel.getSelectedItem(),
                tablas, ritmos, perfil);
    }

    private void mostrar() {
        if (nivel.getSelectedItem() == null) return;
        SesionGenerada s = armar();
        estructura.setText("<html><div style='width:280px'>" + Textos.estructura(s.salida()) + "</div></html>");
        minutos.setText(Textos.km(s.salida().km()) + " · " + Textos.duracion(s.salida().minutos()));
        pack();
    }

    private static void fila(JPanel p, int fila, String etiqueta, Component campo) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = fila;
        c.anchor = GridBagConstraints.NORTHWEST;
        c.insets = new Insets(3, 0, 3, 12);
        JLabel l = new JLabel(etiqueta);
        l.setForeground(Estilo.gris());
        p.add(l, c);
        c.gridx = 1;
        c.weightx = 1;
        c.insets = new Insets(3, 0, 3, 0);
        p.add(campo, c);
    }
}
