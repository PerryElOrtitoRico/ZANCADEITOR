package com.running.ui;

import com.formdev.flatlaf.FlatLightLaf;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JTable;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.table.JTableHeader;

/**
 * Estilo del programa: grises de FlatLaf, bordes de 1 px, sin tarjetas ni chips. El color aparece solo en
 * los cuatro discos y en el foco azul. Los valores salen de la maqueta.
 */
final class Estilo {

    static final Color FONDO = new Color(0xf2f2f2);
    static final Color PANEL = Color.WHITE;
    static final Color BORDE = new Color(0xc4c4c4);
    static final Color GRILLA = new Color(0xdcdcdc);
    static final Color TEXTO = new Color(0x1f1f1f);
    static final Color GRIS = new Color(0x6e6e6e);
    static final Color SELECCION = new Color(0x2675bf);
    static final Color FOCO = new Color(0x4b97f9);
    static final Color CABECERA = new Color(0xe9e9e9);

    /** Los cuatro discos: rojo, amarillo, azul y verde. */
    static final Color[] DISCOS = {new Color(0xE53935), new Color(0xFDD835), new Color(0x1E5BD8), new Color(0x43A047)};

    private Estilo() {}

    /** Instala FlatLaf y los colores de la maqueta; llamar antes de crear cualquier componente. */
    static void instalar() {
        FlatLightLaf.setup();
        UIManager.put("Panel.background", FONDO);
        UIManager.put("Component.focusColor", FOCO);
        UIManager.put("Component.focusedBorderColor", FOCO);
        UIManager.put("Component.borderColor", BORDE);
        UIManager.put("Component.focusWidth", 1);
        UIManager.put("Component.arc", 3);
        UIManager.put("Button.arc", 3);
        UIManager.put("TextComponent.arc", 3);
        UIManager.put("Table.background", PANEL);
        UIManager.put("Table.foreground", TEXTO);
        UIManager.put("Table.gridColor", GRILLA);
        UIManager.put("Table.selectionBackground", SELECCION);
        UIManager.put("Table.selectionForeground", Color.WHITE);
        UIManager.put("TableHeader.background", CABECERA);
        UIManager.put("TableHeader.bottomSeparatorColor", BORDE);
        UIManager.put("TabbedPane.selectedBackground", PANEL);
        UIManager.put("TabbedPane.underlineColor", SELECCION);
    }

    static Border bordeFino() {
        return BorderFactory.createLineBorder(BORDE, 1);
    }

    /** Aspecto común de las tablas: filas de 24 px, grilla gris y cabecera fija. */
    static void ajustarTabla(JTable t) {
        t.setRowHeight(24);
        t.setShowGrid(true);
        t.setGridColor(GRILLA);
        t.setIntercellSpacing(new Dimension(1, 1));
        t.setFillsViewportHeight(true);
        t.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        JTableHeader h = t.getTableHeader();
        h.setReorderingAllowed(false);
    }

    /** Los cuatro discos en fila, para la barra superior. */
    static JComponent discos() {
        return new JComponent() {
            {
                setPreferredSize(new Dimension(4 * 11 + 3 * 3, 11));
                setMinimumSize(getPreferredSize());
                setOpaque(false);
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int y = (getHeight() - 11) / 2;
                for (int i = 0; i < DISCOS.length; i++) {
                    g2.setColor(DISCOS[i]);
                    g2.fillOval(i * 14, y, 11, 11);
                }
                g2.dispose();
            }
        };
    }

    /** El ícono de la ventana: los corredores de {@code /icono/}; si faltan, los cuatro discos dibujados. */
    static List<Image> iconos() {
        List<Image> res = new ArrayList<>();
        for (int s : new int[]{16, 32, 48, 64, 128}) {
            try (InputStream in = Estilo.class.getResourceAsStream("/icono/running-" + s + ".png")) {
                if (in != null) res.add(ImageIO.read(in));
            } catch (IOException e) {
                // sin ese tamaño: queda el resto o los discos
            }
        }
        return res.isEmpty() ? iconosDibujados() : res;
    }

    /** Los cuatro discos en cuadrícula de 2 × 2, dibujados (sin archivos). */
    private static List<Image> iconosDibujados() {
        List<Image> res = new ArrayList<>();
        for (int s : new int[]{16, 32, 48, 64, 128}) {
            BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int margen = Math.max(1, s / 10);
            int d = (s - 2 * margen - Math.max(1, s / 16)) / 2;
            int paso = d + Math.max(1, s / 16);
            for (int i = 0; i < 4; i++) {
                g.setColor(DISCOS[i]);
                g.fillOval(margen + (i % 2) * paso, margen + (i / 2) * paso, d, d);
            }
            g.dispose();
            res.add(img);
        }
        return res;
    }
}
