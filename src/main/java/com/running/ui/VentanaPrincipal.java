package com.running.ui;

import com.running.service.datos.Database;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.WindowConstants;
import panel.cliente.ConexionPanel;
import panel.cliente.PanelCompartido;

/** La ventana: el {@link Contenido} y el menú Panel; al cerrarse cierra la base y la conexión con el Panel. */
public final class VentanaPrincipal extends JFrame {

    private VentanaPrincipal(Database db, PanelCompartido panel) {
        super("ZANCADEITOR");
        setIconImages(Estilo.iconos());
        Contenido contenido = new Contenido(db, panel);
        setJMenuBar(armarMenu(panel));
        setContentPane(contenido);

        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                contenido.cerrar();
                panel.close(); // primero: así el hilo de envío no sobrevive a un fallo al cerrar la base
                try {
                    db.close();
                } catch (Exception ignorada) {
                    // se está cerrando el programa
                }
            }
        });
        setSize(1240, 780);
        setLocationRelativeTo(null);
    }

    private JMenuBar armarMenu(PanelCompartido panel) {
        JMenuBar barra = new JMenuBar();
        JMenu menuPanel = new JMenu("Panel");
        JMenuItem conexion = new JMenuItem("Conexión con el panel…");
        conexion.addActionListener(e -> ConexionPanelDialog.mostrar(this, panel));
        menuPanel.add(conexion);
        barra.add(menuPanel);
        return barra;
    }

    /** Abre la base y muestra la ventana; si la base no abre, muestra el motivo y sale sin tocar nada. */
    public static void iniciar() {
        Database db;
        try {
            db = Database.abrir(Database.rutaPorDefecto());
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, e.getMessage(), "No se pudo abrir la base de datos",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }
        PanelCompartido panel = new PanelCompartido(ConexionPanel.abrir(Database.rutaPorDefecto().getParent()));
        try {
            new VentanaPrincipal(db, panel).setVisible(true);
        } catch (RuntimeException e) {
            panel.close();
            try {
                db.close();
            } catch (Exception ignorada) {
                // ya se informa el error original
            }
            JOptionPane.showMessageDialog(null, e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
