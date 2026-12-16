package com.running.ui;

import com.francos.ui.EstadoVacio;
import com.francos.ui.TemaFrancOS;
import com.running.model.Zapatilla;
import com.running.service.datos.ZapatillaRepo;
import com.running.service.fotos.BuscadorFotos;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.imageio.ImageIO;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;

/** Sección Calzado: las zapatillas en tarjetas (doble clic para editar) y el botón para agregar. */
final class CalzadoPanel extends JPanel implements Recargable {

    private final ZapatillaRepo repo;
    private final BuscadorFotos buscador;
    private final Supplier<String> reenviarPlan;
    private final Consumer<String> estado;
    private final JPanel grilla = new JPanel(new GridLayout(0, 3, 12, 12));
    private final CardLayout cartas = new CardLayout();

    /**
     * @param reenviarPlan vuelve a subir el plan al Panel; devuelve el aviso si falló o no hay plan, o vacío
     */
    CalzadoPanel(ZapatillaRepo repo, BuscadorFotos buscador, Supplier<String> reenviarPlan, Consumer<String> estado) {
        setLayout(cartas);
        this.repo = repo;
        this.buscador = buscador;
        this.reenviarPlan = reenviarPlan;
        this.estado = estado;

        JPanel datos = new JPanel(new BorderLayout(0, 12));
        datos.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        JButton agregar = TemaFrancOS.botonPrincipal("Agregar zapatilla");
        agregar.addActionListener(e -> abrir(null));
        JPanel arriba = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        arriba.add(agregar);
        datos.add(arriba, BorderLayout.NORTH);
        // shortcut: 3 columnas fijas; si la ventana queda angosta o ancha se ven apretadas o con aire, pasar a un layout que acomode
        JPanel arribaGrilla = new JPanel(new BorderLayout());
        arribaGrilla.add(grilla, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(arribaGrilla);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        datos.add(scroll, BorderLayout.CENTER);
        add(datos, "datos");
        add(new EstadoVacio("Todavía no hay zapatillas",
                "Cargá tus zapatillas para llevar la cuenta de los km de cada una y saber cuándo jubilarlas.", "Agregar zapatilla", () -> abrir(null)),
                "vacio");
        recargar();
    }

    @Override
    public void recargar() {
        grilla.removeAll();
        try {
            Map<String, Double> km = repo.kmHechos();
            List<Zapatilla> zapatillas = ZapatillaRepo.ordenarParaTarjetas(repo.listar(), km);
            for (Zapatilla z : zapatillas) grilla.add(tarjeta(z, ZapatillaRepo.km(z, km)));
            cartas.show(this, zapatillas.isEmpty() ? "vacio" : "datos");
        } catch (SQLException e) {
            cartas.show(this, "datos");
            estado.accept("No se pudieron leer las zapatillas: " + e.getMessage());
        }
        revalidate();
        repaint();
    }

    private TarjetaZapatilla tarjeta(Zapatilla z, double km) {
        TarjetaZapatilla t = new TarjetaZapatilla(z, km, foto(z.id()));
        t.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        t.setToolTipText("Doble clic para editar");
        t.setFocusable(true);
        t.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                t.requestFocusInWindow();
                if (e.getClickCount() == 2) abrir(z);
            }
        });
        t.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusGained(java.awt.event.FocusEvent e) {
                t.repaint();
            }

            @Override
            public void focusLost(java.awt.event.FocusEvent e) {
                t.repaint();
            }
        });
        // con teclado: Tab hasta la tarjeta y Enter la abre
        t.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "abrir");
        t.getActionMap().put("abrir", new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                abrir(z);
            }
        });
        return t;
    }

    /** La foto guardada de la zapatilla o null si no tiene o no se puede leer. */
    BufferedImage foto(String id) {
        Path archivo = repo.carpetaFotos().resolve(id + ".jpg");
        try {
            return java.nio.file.Files.exists(archivo) ? ImageIO.read(archivo.toFile()) : null;
        } catch (java.io.IOException e) {
            return null;
        }
    }

    /** Abre el diálogo para agregar ({@code z} null) o editar; si cambió algo, recarga y reenvía el plan al Panel. */
    private void abrir(Zapatilla z) {
        ZapatillaDialog d = new ZapatillaDialog(javax.swing.SwingUtilities.getWindowAncestor(this), repo, buscador, z,
                z == null ? null : foto(z.id()));
        d.setVisible(true);
        if (!d.cambio()) return;
        recargar();
        String falla = reenviarPlan.get();
        if (!falla.isEmpty()) estado.accept(falla);
    }
}
