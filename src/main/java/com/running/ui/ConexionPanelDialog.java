package com.running.ui;

import com.running.service.datos.Database;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutionException;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import panel.cliente.ConexionPanel;
import panel.cliente.NombreDispositivo;
import panel.cliente.PanelCompartido;
import panel.cliente.TextosConexion;
import panel.cliente.ValidacionConexion;
import panel.core.ConfigPanel;
import panel.core.PanelClient;

/** Ventana «Conexión con el panel»: dirección, token, dispositivo y prueba. Los datos van en la carpeta de running. */
final class ConexionPanelDialog extends JDialog {

    private final PanelCompartido panel;
    private final Path carpetaDatos = Database.rutaPorDefecto().getParent();

    private final JTextField url = new JTextField(32);
    private final JPasswordField token = new JPasswordField(32);
    private final JCheckBox mostrar = new JCheckBox("Mostrar");
    private final JTextField dispositivo = new JTextField(32);
    private final JCheckBox enviar = new JCheckBox("Enviar al panel");
    private final JButton probar = new JButton("Probar conexión");
    private final JButton guardar = new JButton("Guardar");
    private final JButton cancelar = new JButton("Cancelar");
    private final JLabel estado = new JLabel(" ");

    private ConexionPanelDialog(JFrame dueno, PanelCompartido panel) {
        super(dueno, "Conexión con el panel", true);
        this.panel = panel;
        prellenar();

        JPanel formulario = new JPanel(new GridBagLayout());
        formulario.setBorder(BorderFactory.createEmptyBorder(12, 12, 6, 12));
        int fila = 0;
        formulario.add(new JLabel("Dirección del panel:"), celda(0, fila));
        GridBagConstraints campo = celda(1, fila++);
        campo.gridwidth = 2;
        formulario.add(url, campo);
        formulario.add(new JLabel("Token:"), celda(0, fila));
        formulario.add(token, celda(1, fila));
        formulario.add(mostrar, celda(2, fila++));
        formulario.add(new JLabel("Dispositivo:"), celda(0, fila));
        campo = celda(1, fila++);
        campo.gridwidth = 2;
        formulario.add(dispositivo, campo);
        campo = celda(1, fila++);
        campo.gridwidth = 2;
        formulario.add(enviar, campo);
        campo = celda(0, fila);
        campo.gridwidth = 3;
        formulario.add(estado, campo);

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        botones.add(probar);
        botones.add(Box.createHorizontalStrut(12));
        botones.add(guardar);
        botones.add(cancelar);

        setLayout(new BorderLayout());
        add(formulario, BorderLayout.CENTER);
        add(botones, BorderLayout.SOUTH);

        char ocultar = token.getEchoChar();
        mostrar.addActionListener(e -> token.setEchoChar(mostrar.isSelected() ? (char) 0 : ocultar));
        probar.addActionListener(e -> probarConexion());
        guardar.addActionListener(e -> guardarConfiguracion());
        cancelar.addActionListener(e -> dispose());
        getRootPane().setDefaultButton(guardar);
        pack();
        setLocationRelativeTo(dueno);
    }

    static void mostrar(JFrame dueno, PanelCompartido panel) {
        new ConexionPanelDialog(dueno, panel).setVisible(true);
    }

    private static GridBagConstraints celda(int x, int y) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = x;
        c.gridy = y;
        c.anchor = GridBagConstraints.WEST;
        c.fill = x == 1 ? GridBagConstraints.HORIZONTAL : GridBagConstraints.NONE;
        c.weightx = x == 1 ? 1 : 0;
        c.insets = new Insets(3, 3, 3, 3);
        return c;
    }

    private void prellenar() {
        ConfigPanel cfg = ConfigPanel.cargar(carpetaDatos.resolve("panel-cliente.properties"));
        url.setText(cfg.url());
        token.setText(cfg.token());
        dispositivo.setText(cfg.dispositivo().isEmpty() ? NombreDispositivo.porDefecto(System.getenv())
                : cfg.dispositivo());
        boolean hayDatos = !cfg.url().isEmpty() && !cfg.token().isEmpty();
        enviar.setSelected(!hayDatos || cfg.activo());
    }

    private String urlEscrita() {
        return url.getText().trim();
    }

    private String tokenEscrito() {
        return new String(token.getPassword()).trim();
    }

    private String dispositivoEscrito() {
        String d = dispositivo.getText().trim();
        return d.isEmpty() ? NombreDispositivo.porDefecto(System.getenv()) : d;
    }

    /** Muestra los errores de validación; devuelve true si no había ninguno. */
    private boolean validar() {
        List<String> errores = ValidacionConexion.errores(urlEscrita(), tokenEscrito());
        if (errores.isEmpty()) return true;
        JOptionPane.showMessageDialog(this, String.join("\n", errores), "Revisá los datos",
                JOptionPane.WARNING_MESSAGE);
        return false;
    }

    private void ocupado(boolean si, String texto) {
        for (JButton b : new JButton[]{probar, guardar, cancelar}) b.setEnabled(!si);
        estado.setText(texto);
        setCursor(si ? Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR) : Cursor.getDefaultCursor());
    }

    private void probarConexion() {
        if (!validar()) return;
        String u = urlEscrita();
        String t = tokenEscrito();
        ocupado(true, "Probando…");
        new SwingWorker<PanelClient.Conexion, Void>() {
            @Override
            protected PanelClient.Conexion doInBackground() {
                return ConexionPanel.probarValores(u, t);
            }

            @Override
            protected void done() {
                ocupado(false, " ");
                PanelClient.Conexion res;
                try {
                    res = get();
                } catch (InterruptedException | ExecutionException e) {
                    res = PanelClient.Conexion.SIN_RESPUESTA;
                }
                String texto = switch (res) {
                    case OK -> "Conectado";
                    case NO_AUTORIZADO -> "Token inválido";
                    case SIN_RESPUESTA -> "No responde";
                };
                JOptionPane.showMessageDialog(ConexionPanelDialog.this, texto, "Probar conexión",
                        res == PanelClient.Conexion.OK ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.WARNING_MESSAGE);
            }
        }.execute();
    }

    private void guardarConfiguracion() {
        if (!validar()) return;
        String u = urlEscrita();
        String t = tokenEscrito();
        String d = dispositivoEscrito();
        boolean enviarAlPanel = enviar.isSelected();
        ocupado(true, "Guardando…");
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                ConexionPanel.guardarConfig(carpetaDatos, u, t, d, enviarAlPanel);
                panel.reabrir(() -> ConexionPanel.abrir(carpetaDatos));
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    dispose();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    ocupado(false, " ");
                } catch (ExecutionException e) {
                    ocupado(false, " ");
                    JOptionPane.showMessageDialog(ConexionPanelDialog.this,
                            "No se pudo guardar la configuración: " + TextosConexion.causa(e.getCause()), "Error",
                            JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }
}
