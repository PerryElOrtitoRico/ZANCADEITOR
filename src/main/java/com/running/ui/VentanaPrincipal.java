package com.running.ui;

import com.running.service.datos.CicloRepo;
import com.running.service.datos.CorredorRepo;
import com.running.service.datos.Database;
import com.running.service.datos.RegistroRepo;
import com.running.service.datos.TablasRepo;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import panel.cliente.ConexionPanel;
import panel.cliente.PanelCompartido;
import javax.swing.WindowConstants;

/** Ventana con las pestañas Corredor, Plantillas, Macrociclo, Plan y Progreso, barra de estado y menú Panel. */
public final class VentanaPrincipal extends JFrame {

    private final JLabel barraEstado = new JLabel(" ");

    private VentanaPrincipal(Database db, PanelCompartido panel) {
        super("ZANCADEITOR");
        setIconImages(Estilo.iconos());

        JTabbedPane pestanas = new JTabbedPane();
        pestanas.addTab("Corredor", new CorredorPanel(new CorredorRepo(db), this::estado));
        pestanas.addTab("Plantillas", new PlantillasPanel(new TablasRepo(db), this::estado));
        pestanas.addTab("Macrociclo", new MacrocicloPanel(new CicloRepo(db), this::estado));
        pestanas.addTab("Plan", new PlanPanel(new CicloRepo(db), new CorredorRepo(db), new TablasRepo(db),
                new RegistroRepo(db), panel, this::estado));
        pestanas.addTab("Progreso", new ProgresoPanel(new CicloRepo(db), new CorredorRepo(db), new RegistroRepo(db),
                this::estado));

        // Las pestañas que muestran datos de otras vuelven a leerlos al abrirse
        pestanas.addChangeListener(e -> {
            if (pestanas.getSelectedComponent() instanceof Recargable r) r.recargar();
        });

        setJMenuBar(armarMenu(panel));
        JPanel contenido = new JPanel(new BorderLayout());
        contenido.add(armarBarra(), BorderLayout.NORTH);
        contenido.add(pestanas, BorderLayout.CENTER);
        contenido.add(armarEstado(db), BorderLayout.SOUTH);
        setContentPane(contenido);

        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                panel.close(); // primero: así el hilo de envío no sobrevive a un fallo al cerrar la base
                try {
                    db.close();
                } catch (Exception ignorada) {
                    // se está cerrando el programa
                }
            }
        });
        setSize(1100, 760);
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

    /** Barra superior con los cuatro discos y el nombre. */
    private static JPanel armarBarra() {
        JPanel barra = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 7));
        barra.setBackground(Estilo.CABECERA);
        barra.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Estilo.BORDE));
        barra.add(Estilo.discos());
        JLabel nombre = new JLabel("ZANCADEITOR");
        nombre.setFont(nombre.getFont().deriveFont(java.awt.Font.BOLD));
        barra.add(nombre);
        return barra;
    }

    private JPanel armarEstado(Database db) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Estilo.BORDE),
                BorderFactory.createEmptyBorder(4, 12, 4, 12)));
        barraEstado.setForeground(Estilo.GRIS);
        p.add(barraEstado, BorderLayout.CENTER);
        JLabel datos = new JLabel("Datos: " + Database.rutaPorDefecto());
        datos.setForeground(Estilo.GRIS);
        p.add(datos, BorderLayout.EAST);
        return p;
    }

    private void estado(String texto) {
        barraEstado.setText(texto);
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
