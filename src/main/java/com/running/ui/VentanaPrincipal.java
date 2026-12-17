package com.running.ui;

import com.running.model.Usuario;
import com.running.service.datos.Database;
import com.running.service.datos.UsuarioRepo;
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

/**
 * La ventana de un perfil: el {@link Contenido} y los menús Perfil y Panel; al cerrarse cierra la base y la conexión
 * con el Panel, salvo que se haya cambiado de perfil (las sigue usando la ventana nueva).
 */
public final class VentanaPrincipal extends JFrame {

    private final Database db;
    private final PanelCompartido panel;
    private Usuario usuario;
    private boolean cerrarBaseAlSalir = true;

    private VentanaPrincipal(Database db, PanelCompartido panel, Usuario usuario) throws java.sql.SQLException {
        super(titulo(usuario));
        this.db = db;
        this.panel = panel;
        this.usuario = usuario;
        setIconImages(Estilo.iconos());
        Contenido contenido = new Contenido(db, panel, usuario, new UsuarioRepo(db).esPrimero(usuario.id()));
        setJMenuBar(armarMenu(panel));
        setContentPane(contenido);

        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                contenido.cerrar();
                if (!cerrarBaseAlSalir) return;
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
        JMenu menuPerfil = new JMenu("Perfil");
        JMenuItem cambiar = new JMenuItem("Cambiar de perfil…");
        cambiar.addActionListener(e -> cambiarPerfil());
        menuPerfil.add(cambiar);
        JMenuItem renombrar = new JMenuItem("Renombrar perfil…");
        renombrar.addActionListener(e -> renombrarPerfil());
        menuPerfil.add(renombrar);
        barra.add(menuPerfil);
        JMenu menuPanel = new JMenu("Panel");
        JMenuItem conexion = new JMenuItem("Conexión con el panel…");
        conexion.addActionListener(e -> ConexionPanelDialog.mostrar(this, panel));
        menuPanel.add(conexion);
        barra.add(menuPanel);
        return barra;
    }

    private static String titulo(Usuario u) {
        return "ZANCADEITOR — " + u.nombre();
    }

    /** Abre una ventana del perfil elegido con la misma base y el mismo Panel, y cierra esta sin cerrarlos. */
    private void cambiarPerfil() {
        try {
            Usuario u = SelectorPerfil.elegir(new UsuarioRepo(db), true);
            if (u == null || u.id() == usuario.id()) return;
            new VentanaPrincipal(db, panel, u).setVisible(true);
            cerrarBaseAlSalir = false; // la base y el Panel siguen abiertos: los usa la ventana nueva
            dispose();
        } catch (Exception e) {
            Avisos.error(this, "No se pudo cambiar de perfil", e);
        }
    }

    private void renombrarPerfil() {
        Object nombre = JOptionPane.showInputDialog(this, "Nuevo nombre del perfil:", "Renombrar perfil",
                JOptionPane.QUESTION_MESSAGE, null, null, usuario.nombre());
        if (nombre == null || nombre.toString().isBlank()) return;
        try {
            new UsuarioRepo(db).renombrar(usuario.id(), nombre.toString());
            usuario = new Usuario(usuario.id(), nombre.toString().strip());
            setTitle(titulo(usuario));
        } catch (Exception e) {
            Avisos.error(this, "No se pudo renombrar el perfil", e);
        }
    }

    /**
     * Abre la base, elige el perfil y muestra la ventana; si la base no abre, muestra el motivo y sale sin tocar nada.
     * Si se cancela la elección del perfil, cierra la base y no abre la ventana.
     */
    public static void iniciar() {
        Database db;
        try {
            db = Database.abrir(Database.rutaPorDefecto());
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, e.getMessage(), "No se pudo abrir la base de datos",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }
        Usuario usuario;
        try {
            usuario = SelectorPerfil.elegir(new UsuarioRepo(db), false);
        } catch (Exception e) {
            usuario = null;
            JOptionPane.showMessageDialog(null, e.getMessage(), "No se pudo elegir el perfil", JOptionPane.ERROR_MESSAGE);
        }
        if (usuario == null) {
            try {
                db.close();
            } catch (Exception ignorada) {
                // no se abre nada
            }
            return;
        }
        PanelCompartido panel = new PanelCompartido(ConexionPanel.abrir(Database.rutaPorDefecto().getParent()));
        try {
            new VentanaPrincipal(db, panel, usuario).setVisible(true);
        } catch (Exception e) {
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
