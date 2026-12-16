package com.running.ui;

import com.francos.ui.TemaFrancOS;
import com.running.model.Zapatilla;
import com.running.registro.Calzado;
import com.running.registro.UsoZapatilla;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.stream.Collectors;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

/** Tarjeta de una zapatilla: foto, km hechos sobre los máximos, anillo con el porcentaje y nombre con sus usos. */
final class TarjetaZapatilla extends JPanel {

    static final int LADO_FOTO = 120;

    /**
     * @param foto la foto ya leída o null para el lugar vacío
     */
    TarjetaZapatilla(Zapatilla z, double kmHechos, BufferedImage foto) {
        super(new BorderLayout(16, 10));
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        boolean jubilada = Calzado.jubilada(kmHechos, z.kmMaximos());

        JLabel imagen = new JLabel(foto == null ? "Sin foto" : null,
                foto == null ? null : new ImageIcon(escalar(foto, LADO_FOTO)), SwingConstants.CENTER);
        imagen.setForeground(Estilo.gris());
        Dimension cuadrado = new Dimension(LADO_FOTO, LADO_FOTO);
        imagen.setPreferredSize(cuadrado);
        imagen.setMinimumSize(cuadrado);
        imagen.setMaximumSize(cuadrado);
        if (foto == null) imagen.setBorder(BorderFactory.createDashedBorder(Estilo.linea(), 4, 3));
        imagen.setAlignmentX(LEFT_ALIGNMENT);

        JLabel km = new JLabel(Math.round(kmHechos) + "/" + Math.round(z.kmMaximos()) + " km");
        km.setFont(TemaFrancOS.letra(22f, Font.BOLD));
        km.setAlignmentX(LEFT_ALIGNMENT);
        JPanel izquierda = new JPanel();
        izquierda.setOpaque(false);
        izquierda.setLayout(new BoxLayout(izquierda, BoxLayout.Y_AXIS));
        izquierda.add(imagen);
        izquierda.add(javax.swing.Box.createVerticalStrut(6));
        izquierda.add(km);
        if (jubilada) {
            JLabel jub = new JLabel("Jubilada");
            jub.setForeground(Estilo.gris());
            jub.setFont(TemaFrancOS.letra(14f, Font.BOLD));
            jub.setAlignmentX(LEFT_ALIGNMENT);
            izquierda.add(jub);
        }
        add(izquierda, BorderLayout.WEST);
        if (!jubilada) add(new Anillo(Calzado.porcentaje(kmHechos, z.kmMaximos())), BorderLayout.CENTER);

        String usos = z.usos().stream().map(UsoZapatilla::texto).collect(Collectors.joining(", "));
        JLabel nombre = new JLabel("<html><b>" + html(z.marca() + " " + z.modelo()) + "</b>"
                + (usos.isEmpty() ? "" : " - <i>" + html(usos) + "</i>") + "</html>");
        nombre.setFont(TemaFrancOS.letra(14f, Font.PLAIN));
        add(nombre, BorderLayout.SOUTH);
        getAccessibleContext().setAccessibleName(z.marca() + " " + z.modelo() + ", " + km.getText()
                + (jubilada ? ", jubilada" : ", " + Calzado.porcentaje(kmHechos, z.kmMaximos()) + " %"));
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(Estilo.contenido());
        g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
        g2.setColor(hasFocus() ? Estilo.acento() : Estilo.linea());
        g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
        g2.dispose();
    }

    /** La imagen achicada para entrar en un cuadrado de {@code lado} px, sin deformarla. */
    static java.awt.Image escalar(BufferedImage img, int lado) {
        double f = Math.min((double) lado / img.getWidth(), (double) lado / img.getHeight());
        return img.getScaledInstance(Math.max(1, (int) (img.getWidth() * f)), Math.max(1, (int) (img.getHeight() * f)),
                java.awt.Image.SCALE_SMOOTH);
    }

    private static String html(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** Anillo amarillo grueso con el porcentaje en el centro. */
    private static final class Anillo extends JComponent {
        private final int porcentaje;

        Anillo(int porcentaje) {
            this.porcentaje = porcentaje;
            setPreferredSize(new Dimension(130, 130));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int grosor = 16;
            int d = Math.min(getWidth(), getHeight()) - grosor - 4;
            int x = (getWidth() - d) / 2;
            int y = (getHeight() - d) / 2;
            g2.setStroke(new BasicStroke(grosor, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(Estilo.linea());
            g2.drawOval(x, y, d, d);
            g2.setColor(Estilo.amarillo());
            if (porcentaje > 0) g2.drawArc(x, y, d, d, 90, -Math.round(porcentaje * 3.6f));
            g2.setColor(Estilo.texto());
            g2.setFont(TemaFrancOS.letra(26f, Font.BOLD));
            FontMetrics fm = g2.getFontMetrics();
            String t = porcentaje + "%";
            g2.drawString(t, (getWidth() - fm.stringWidth(t)) / 2, (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
            g2.dispose();
        }
    }
}
